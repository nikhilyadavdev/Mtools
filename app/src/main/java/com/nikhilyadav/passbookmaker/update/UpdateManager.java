package com.nikhilyadav.passbookmaker.update;

import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.nikhilyadav.passbookmaker.PdfProvider;
import com.nikhilyadav.passbookmaker.R;
import com.nikhilyadav.passbookmaker.util.UiDialogs;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Checks GitHub Releases on Home launch, downloads a newer APK into app cache
 * and opens Android's package installer through PdfProvider's read-only update URI.
 * All prompts use custom framework dialogs from {@link UiDialogs}.
 */
public final class UpdateManager {
    private static final String APK_NAME = "Mtools-update.apk";
    private static volatile boolean checking = false;
    private static File pendingApk;
    private static UpdateRelease pendingRelease;
    private static Dialog activeDialog;

    private UpdateManager() {
    }

    /** Retries installation after the user grants "install unknown apps". */
    public static void onResume(Activity activity) {
        if (activity == null) return;
        File apk = pendingApk;
        UpdateRelease release = pendingRelease;
        if (apk == null || release == null || !apk.exists()) return;
        if (Build.VERSION.SDK_INT >= 26
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            return;
        }
        pendingApk = null;
        pendingRelease = null;
        dismissActiveDialog();
        install(activity, apk, release);
    }

    /** Dismisses any update dialog when its host activity goes away. */
    public static void onDestroy(Activity activity) {
        dismissActiveDialog();
    }

    public static void checkOnLaunch(final Activity activity) {
        if (activity == null || activity.isFinishing()) return;
        if (checking) return;
        final String current = installedVersion(activity);
        if (current.isEmpty()) return;
        checking = true;
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                UpdateRelease release = null;
                try {
                    release = GitHubReleases.fetchLatest();
                } catch (Exception ignored) {
                } finally {
                    checking = false;
                }
                if (release == null || !release.hasApk()) return;
                if (!VersionCompare.isNewer(release.version(), current)) return;
                final UpdateRelease ready = release;
                safeRunOnUi(activity, new Runnable() {
                    @Override
                    public void run() {
                        showUpdateDialog(activity, ready, current);
                    }
                });
            }
        }, "mtools-update-check");
        worker.setDaemon(true);
        worker.start();
    }

    private static String installedVersion(Activity activity) {
        try {
            PackageInfo info = activity.getPackageManager()
                    .getPackageInfo(activity.getPackageName(), 0);
            return info.versionName == null ? "" : info.versionName.trim();
        } catch (Exception e) {
            return "";
        }
    }

    private static String versionLabel(String version) {
        String v = version == null ? "" : version.trim();
        if (v.isEmpty()) return "v—";
        return v.startsWith("v") || v.startsWith("V") ? "v" + v.substring(1) : "v" + v;
    }

    private static void showUpdateDialog(final Activity activity, final UpdateRelease release,
                                         String current) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        final Dialog dialog = UiDialogs.createCard(activity, R.layout.dialog_update);
        TextView installed = dialog.findViewById(R.id.update_installed_version);
        TextView latest = dialog.findViewById(R.id.update_latest_version);
        TextView notes = dialog.findViewById(R.id.update_notes);
        installed.setText(versionLabel(current));
        latest.setText(versionLabel(release.version()));

        String cleanNotes = UpdateNotes.format(release.notes(), 420);
        notes.setText(cleanNotes.isEmpty()
                ? activity.getString(R.string.update_no_notes) : cleanNotes);

        dialog.findViewById(R.id.btn_update_now).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissActiveDialog();
                startDownload(activity, release);
            }
        });
        dialog.findViewById(R.id.btn_update_later).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissActiveDialog();
            }
        });
        showDialog(activity, dialog);
    }

    private static final class ProgressUi {
        final Dialog dialog;
        final ProgressBar bar;
        final TextView percent;
        final TextView status;

        ProgressUi(Dialog dialog, ProgressBar bar, TextView percent, TextView status) {
            this.dialog = dialog;
            this.bar = bar;
            this.percent = percent;
            this.status = status;
        }
    }

    private static void startDownload(final Activity activity, final UpdateRelease release) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        final Dialog progress = UiDialogs.createCard(activity, R.layout.dialog_update_progress);
        progress.setCancelable(false);
        progress.setCanceledOnTouchOutside(false);
        TextView subtitle = progress.findViewById(R.id.update_progress_subtitle);
        ProgressBar bar = progress.findViewById(R.id.update_progress_bar);
        TextView percent = progress.findViewById(R.id.update_progress_percent);
        TextView status = progress.findViewById(R.id.update_progress_status);
        subtitle.setText(activity.getString(R.string.update_progress_subtitle, release.version()));
        bar.setIndeterminate(true);
        percent.setText("…");
        status.setText(R.string.update_progress_waiting);
        final ProgressUi ui = new ProgressUi(progress, bar, percent, status);
        showDialog(activity, progress);

        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                final File file;
                try {
                    file = download(activity, release, ui);
                } catch (Exception e) {
                    final Exception error = e;
                    safeRunOnUi(activity, new Runnable() {
                        @Override
                        public void run() {
                            dismissActiveDialog();
                            showDownloadFailed(activity, release, error);
                        }
                    });
                    return;
                }
                safeRunOnUi(activity, new Runnable() {
                    @Override
                    public void run() {
                        dismissActiveDialog();
                        if (file != null) install(activity, file, release);
                    }
                });
            }
        }, "mtools-update-download");
        worker.setDaemon(true);
        worker.start();
    }

    private static File download(final Activity activity, UpdateRelease release,
                                 final ProgressUi ui) throws Exception {
        String urlText = release.apkUrl().trim();
        if (urlText.isEmpty()) throw new Exception("No APK asset");
        File dir = new File(activity.getCacheDir(), "update");
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("Cannot create update dir");
        final File target = new File(dir, APK_NAME);
        File part = new File(dir, APK_NAME + ".part");
        if (part.exists()) part.delete();
        if (target.exists()) target.delete();

        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            conn = (HttpURLConnection) new URL(urlText).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", "Mtools-Android");
            conn.setInstanceFollowRedirects(true);
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
            final int total = conn.getContentLength();
            in = conn.getInputStream();
            out = new FileOutputStream(part);
            byte[] buf = new byte[16384];
            long sum = 0L;
            int lastPct = -1;
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                sum += n;
                if (sum > 200L * 1024L * 1024L) throw new Exception("APK too large");
                if (total > 0) {
                    final int pct = (int) Math.min(100L, (sum * 100L) / total);
                    if (pct != lastPct) {
                        lastPct = pct;
                        safeRunOnUi(activity, new Runnable() {
                            @Override
                            public void run() {
                                if (ui.dialog == activeDialog) updateProgress(ui, pct);
                            }
                        });
                    }
                }
            }
            out.flush();
            out.close();
            out = null;
            in.close();
            in = null;
            if (sum <= 0L) throw new Exception("Empty download");
            if (!part.renameTo(target)) throw new Exception("Cannot finalize update");
            validateApk(activity, target);
            return target;
        } catch (Exception e) {
            if (target.exists()) target.delete();
            throw e;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Exception ignored) {
                }
            }
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                }
            }
            if (conn != null) conn.disconnect();
            if (part.exists()) part.delete();
        }
    }

    private static void updateProgress(ProgressUi ui, int pct) {
        ui.bar.setIndeterminate(false);
        ui.bar.setMax(100);
        ui.bar.setProgress(pct);
        ui.percent.setText(pct + "%");
        ui.status.setText(R.string.update_downloading_message);
    }

    private static void validateApk(Activity activity, File apk) throws Exception {
        if (apk == null || !apk.exists() || apk.length() < 1024L) {
            throw new Exception("Invalid APK file");
        }
        PackageInfo info = activity.getPackageManager()
                .getPackageArchiveInfo(apk.getAbsolutePath(), 0);
        if (info == null || !activity.getPackageName().equals(info.packageName)) {
            throw new Exception("Unexpected APK package");
        }
    }

    private static void install(final Activity activity, File apk, final UpdateRelease release) {
        if (Build.VERSION.SDK_INT >= 26
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            pendingApk = apk;
            pendingRelease = release;
            showInstallPermissionDialog(activity, release);
            return;
        }
        clearPendingInstall();
        try {
            Uri uri = new Uri.Builder()
                    .scheme("content")
                    .authority(PdfProvider.AUTHORITY)
                    .appendPath("update")
                    .appendPath(apk.getName())
                    .build();
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(intent);
        } catch (Exception e) {
            showDownloadFailed(activity, release, e);
        }
    }

    private static void showInstallPermissionDialog(final Activity activity,
                                                    final UpdateRelease release) {
        showMessageDialog(activity,
                R.drawable.ic_info, R.drawable.bg_dialog_icon_soft, R.color.primary,
                activity.getString(R.string.update_allow_title),
                activity.getString(R.string.update_allow_message),
                activity.getString(R.string.update_open_settings), new Runnable() {
                    @Override
                    public void run() {
                        dismissActiveDialog();
                        try {
                            activity.startActivity(new Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + activity.getPackageName())));
                        } catch (Exception e) {
                            clearPendingInstall();
                            showDownloadFailed(activity, release, e);
                        }
                    }
                },
                activity.getString(R.string.update_later), new Runnable() {
                    @Override
                    public void run() {
                        clearPendingInstall();
                    }
                },
                new Runnable() {
                    @Override
                    public void run() {
                        clearPendingInstall();
                    }
                });
    }

    private static void clearPendingInstall() {
        pendingApk = null;
        pendingRelease = null;
    }

    private static void showDownloadFailed(final Activity activity, final UpdateRelease release,
                                           Exception error) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        String message = activity.getString(R.string.update_failed_message);
        if (error != null && error.getMessage() != null && !error.getMessage().trim().isEmpty()) {
            message = message + " (" + error.getMessage().trim() + ")";
        }
        showMessageDialog(activity,
                R.drawable.ic_info, R.drawable.bg_dialog_icon_warn, R.color.orange,
                activity.getString(R.string.update_failed_title),
                message,
                activity.getString(R.string.update_open_browser), new Runnable() {
                    @Override
                    public void run() {
                        openReleasePage(activity, release);
                    }
                },
                activity.getString(R.string.update_close), new Runnable() {
                    @Override
                    public void run() {
                        // Informational dialog only.
                    }
                },
                null);
    }

    private static void showMessageDialog(final Activity activity,
                                          int iconRes, int iconBgRes, int iconTintRes,
                                          String title, String message,
                                          String positiveLabel, final Runnable onPositive,
                                          String negativeLabel, final Runnable onNegative,
                                          final Runnable onCancel) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        final Dialog dialog = UiDialogs.createCard(activity, R.layout.dialog_update_message);
        View iconBg = dialog.findViewById(R.id.msg_icon_bg);
        iconBg.setBackgroundResource(iconBgRes);
        ImageView icon = dialog.findViewById(R.id.msg_icon);
        icon.setImageResource(iconRes);
        icon.setColorFilter(activity.getColor(iconTintRes));
        ((TextView) dialog.findViewById(R.id.msg_title)).setText(title);
        ((TextView) dialog.findViewById(R.id.msg_message)).setText(message);

        TextView positive = dialog.findViewById(R.id.msg_positive);
        positive.setText(positiveLabel);
        positive.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissActiveDialog();
                if (onPositive != null) onPositive.run();
            }
        });

        TextView negative = dialog.findViewById(R.id.msg_negative);
        negative.setText(negativeLabel);
        negative.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dismissActiveDialog();
                if (onNegative != null) onNegative.run();
            }
        });

        dialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(DialogInterface d) {
                if (activeDialog == dialog) activeDialog = null;
                if (onCancel != null) onCancel.run();
            }
        });
        showDialog(activity, dialog);
    }

    private static void openReleasePage(Activity activity, UpdateRelease release) {
        String url = release.pageUrl().trim();
        if (url.isEmpty()) url = GitHubReleases.RELEASES_PAGE;
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(activity, R.string.update_install_failed, Toast.LENGTH_LONG).show();
        }
    }

    private static void showDialog(Activity activity, Dialog dialog) {
        dismissActiveDialog();
        activeDialog = dialog;
        UiDialogs.showCentered(activity, dialog);
    }

    private static void dismissActiveDialog() {
        Dialog dialog = activeDialog;
        activeDialog = null;
        if (dialog == null) return;
        try {
            if (dialog.isShowing()) dialog.dismiss();
        } catch (Exception ignored) {
        }
    }

    private static void safeRunOnUi(final Activity activity, final Runnable action) {
        if (activity == null) return;
        try {
            activity.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (activity.isFinishing() || activity.isDestroyed()) return;
                    action.run();
                }
            });
        } catch (Exception ignored) {
        }
    }
}
