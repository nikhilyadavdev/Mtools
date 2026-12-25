package com.nikhilyadav.passbookmaker.update;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import com.nikhilyadav.passbookmaker.PdfProvider;
import com.nikhilyadav.passbookmaker.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Checks GitHub Releases on Home launch, downloads a newer APK into app cache
 * and opens Android's package installer through PdfProvider's read-only update URI.
 */
public final class UpdateManager {
    private static final String APK_NAME = "Mtools-update.apk";
    private static volatile boolean checking = false;
    private static File pendingApk;
    private static UpdateRelease pendingRelease;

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
        install(activity, apk, release);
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

    private static void showUpdateDialog(final Activity activity, final UpdateRelease release,
                                         String current) {
        String message = activity.getString(R.string.update_message, release.version(), current);
        String notes = release.notes().trim();
        if (!notes.isEmpty()) {
            if (notes.length() > 360) notes = notes.substring(0, 360) + "…";
            message = message + "\n\n" + notes;
        }
        new AlertDialog.Builder(activity)
                .setTitle(R.string.update_title)
                .setMessage(message)
                .setPositiveButton(R.string.update_now, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startDownload(activity, release);
                    }
                })
                .setNegativeButton(R.string.update_later, null)
                .show();
    }

    private static void startDownload(final Activity activity, final UpdateRelease release) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        final ProgressDialog progress = new ProgressDialog(activity);
        progress.setTitle(R.string.update_downloading_title);
        progress.setMessage(activity.getString(R.string.update_downloading_message));
        progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        progress.setIndeterminate(true);
        progress.setCancelable(false);
        progress.show();

        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                final File file;
                try {
                    file = download(activity, release, progress);
                } catch (Exception e) {
                    final Exception error = e;
                    safeRunOnUi(activity, new Runnable() {
                        @Override
                        public void run() {
                            dismissQuietly(progress);
                            showDownloadFailed(activity, release, error);
                        }
                    });
                    return;
                }
                safeRunOnUi(activity, new Runnable() {
                    @Override
                    public void run() {
                        dismissQuietly(progress);
                        if (file != null) install(activity, file, release);
                    }
                });
            }
        }, "mtools-update-download");
        worker.setDaemon(true);
        worker.start();
    }

    private static File download(final Activity activity, UpdateRelease release,
                                 final ProgressDialog progress) throws Exception {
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
                                try {
                                    progress.setIndeterminate(false);
                                    progress.setMax(100);
                                    progress.setProgress(pct);
                                } catch (Exception ignored) {
                                }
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
            new AlertDialog.Builder(activity)
                    .setTitle(R.string.update_allow_title)
                    .setMessage(R.string.update_allow_message)
                    .setPositiveButton(R.string.update_open_settings,
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    try {
                                        activity.startActivity(new Intent(
                                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                Uri.parse("package:" + activity.getPackageName())));
                                    } catch (Exception e) {
                                        clearPendingInstall();
                                        showDownloadFailed(activity, release, e);
                                    }
                                }
                            })
                    .setNegativeButton(R.string.update_later,
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    clearPendingInstall();
                                }
                            })
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        @Override
                        public void onCancel(DialogInterface dialog) {
                            clearPendingInstall();
                        }
                    })
                    .show();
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

    private static void clearPendingInstall() {
        pendingApk = null;
        pendingRelease = null;
    }

    private static void showDownloadFailed(final Activity activity, final UpdateRelease release,
                                           Exception error) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        String message = activity.getString(R.string.update_failed_message);
        if (error != null && error.getMessage() != null) {
            message = message + " (" + error.getMessage() + ")";
        }
        new AlertDialog.Builder(activity)
                .setTitle(R.string.update_failed_title)
                .setMessage(message)
                .setPositiveButton(R.string.update_open_browser,
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                openReleasePage(activity, release);
                            }
                        })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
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

    private static void dismissQuietly(ProgressDialog progress) {
        try {
            if (progress != null && progress.isShowing()) progress.dismiss();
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
