package com.nikhilyadav.passbookmaker.idpdf;

import android.app.Dialog;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.nikhilyadav.passbookmaker.BaseToolActivity;
import com.nikhilyadav.passbookmaker.PdfProvider;
import com.nikhilyadav.passbookmaker.R;
import com.nikhilyadav.passbookmaker.util.PdfStore;
import com.nikhilyadav.passbookmaker.util.UiDialogs;

import java.io.File;

/** Image to A4 PDF: two image slots, picker/camera input, crop handoff. */
public class IdPdfActivity extends BaseToolActivity {
    public static final String EXTRA_SOURCE_PATH = "source_path";
    public static final String EXTRA_CROPPED_PATH = "cropped_path";
    public static final String EXTRA_SLOT = "slot";

    public static final int REQ_GALLERY_1 = 101;
    public static final int REQ_GALLERY_2 = 102;
    public static final int REQ_CAMERA_1 = 103;
    public static final int REQ_CAMERA_2 = 104;
    public static final int REQ_CROP = 105;

    private final SlotSession session = new SlotSession();
    private String pendingCameraPath;

    private final ImageView[] thumbs = new ImageView[2];
    private final Bitmap[] thumbBitmaps = new Bitmap[2];
    private final View[] empties = new View[2];
    private final TextView[] statuses = new TextView[2];
    private final View[] btnGallery = new View[2];
    private final View[] btnCamera = new View[2];
    private final View[] btnCrop = new View[2];
    private final View[] btnReplace = new View[2];
    private final View[] btnRemove = new View[2];
    private TextView btnArrange;

    private static final String STATE_SOURCE = "state_source";
    private static final String STATE_CROPPED = "state_cropped";
    private static final String STATE_PENDING_SOURCE = "state_pending_source";
    private static final String STATE_PENDING_SLOT = "state_pending_slot";
    private static final String STATE_CAMERA_PATH = "state_camera_path";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState == null) {
            ImageUtils.clearSession(this);
        }
        setContentView(R.layout.activity_id_pdf);
        bindToolbar(getString(R.string.idpdf_title),
                getString(R.string.idpdf_subtitle),
                getString(R.string.idpdf_badge));
        bindViews();
        if (savedInstanceState != null) restoreState(savedInstanceState);
        refreshSlots();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        String[] sources = new String[]{session.source(0), session.source(1)};
        String[] cropped = new String[]{session.cropped(0), session.cropped(1)};
        outState.putStringArray(STATE_SOURCE, sources);
        outState.putStringArray(STATE_CROPPED, cropped);
        outState.putString(STATE_PENDING_SOURCE, session.pendingStagedSource());
        outState.putInt(STATE_PENDING_SLOT, session.pendingCropSlot());
        outState.putString(STATE_CAMERA_PATH, pendingCameraPath);
    }

    private void restoreState(Bundle state) {
        String[] savedSource = state.getStringArray(STATE_SOURCE);
        String[] savedCropped = state.getStringArray(STATE_CROPPED);
        for (int i = 0; i < 2; i++) {
            String src = null;
            String crop = null;
            if (savedSource != null && i < savedSource.length && savedSource[i] != null
                    && new File(savedSource[i]).exists()) {
                src = savedSource[i];
            }
            if (savedCropped != null && i < savedCropped.length && savedCropped[i] != null
                    && new File(savedCropped[i]).exists()) {
                crop = savedCropped[i];
            }
            session.restoreSlot(i, src, crop);
        }

        int pendingSlot = state.getInt(STATE_PENDING_SLOT, -1);
        String pendingSource = state.getString(STATE_PENDING_SOURCE);
        if (pendingSlot >= 0 && pendingSlot <= 1) {
            boolean validPending = pendingSource != null
                    ? new File(pendingSource).exists()
                    : session.source(pendingSlot) != null;
            if (validPending) {
                session.restorePending(pendingSource, pendingSlot);
            } else if (pendingSource != null) {
                deleteQuietly(pendingSource);
            }
        } else if (pendingSource != null) {
            deleteQuietly(pendingSource);
        }

        String cameraPath = state.getString(STATE_CAMERA_PATH);
        if (cameraPath != null && new File(cameraPath).exists()) {
            pendingCameraPath = cameraPath;
        }
    }

    private void bindViews() {
        thumbs[0] = findViewById(R.id.slot1_thumb);
        thumbs[1] = findViewById(R.id.slot2_thumb);
        empties[0] = findViewById(R.id.slot1_empty);
        empties[1] = findViewById(R.id.slot2_empty);
        statuses[0] = findViewById(R.id.slot1_status);
        statuses[1] = findViewById(R.id.slot2_status);
        btnGallery[0] = findViewById(R.id.btn_slot1_gallery);
        btnGallery[1] = findViewById(R.id.btn_slot2_gallery);
        btnCamera[0] = findViewById(R.id.btn_slot1_camera);
        btnCamera[1] = findViewById(R.id.btn_slot2_camera);
        btnCrop[0] = findViewById(R.id.btn_slot1_crop);
        btnCrop[1] = findViewById(R.id.btn_slot2_crop);
        btnReplace[0] = findViewById(R.id.btn_slot1_replace);
        btnReplace[1] = findViewById(R.id.btn_slot2_replace);
        btnRemove[0] = findViewById(R.id.btn_slot1_remove);
        btnRemove[1] = findViewById(R.id.btn_slot2_remove);
        btnArrange = findViewById(R.id.btn_arrange);

        for (int i = 0; i < 2; i++) {
            final int slot = i;
            btnGallery[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    launchGallery(slot);
                }
            });
            empties[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    launchGallery(slot);
                }
            });
            btnCamera[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    launchCamera(slot);
                }
            });
            btnCrop[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    openCrop(slot);
                }
            });
            btnReplace[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showReplaceDialog(slot);
                }
            });
            btnRemove[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    removeSlot(slot);
                }
            });
        }

        btnArrange.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!session.hasAnyCropped()) return;
                Intent arrange = new Intent(IdPdfActivity.this, ArrangeActivity.class);
                arrange.putExtra(ArrangeActivity.EXTRA_FRONT_PATH, session.cropped(0));
                arrange.putExtra(ArrangeActivity.EXTRA_BACK_PATH, session.cropped(1));
                startActivity(arrange);
            }
        });
    }

    private void showReplaceDialog(final int slot) {
        final Dialog dialog = UiDialogs.createCard(this, R.layout.dialog_replace_image);
        dialog.findViewById(R.id.btn_replace_gallery).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                launchGallery(slot);
            }
        });
        dialog.findViewById(R.id.btn_replace_camera).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                launchCamera(slot);
            }
        });
        dialog.findViewById(R.id.btn_replace_cancel).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        UiDialogs.showCentered(this, dialog);
    }

    private void launchGallery(int slot) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, false);
        try {
            startActivityForResult(intent, slot == 0 ? REQ_GALLERY_1 : REQ_GALLERY_2);
        } catch (Exception e) {
            snack("Gallery nahi mili");
        }
    }

    private void launchCamera(int slot) {
        File file = null;
        try {
            file = PdfStore.newMediaFile(this, "jpg");
            Uri out = PdfProvider.uriForMedia(file);
            Intent take = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            take.putExtra(MediaStore.EXTRA_OUTPUT, out);
            take.setClipData(ClipData.newRawUri("output", out));
            take.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if (take.resolveActivity(getPackageManager()) == null) {
                file.delete();
                snack("Camera app nahi mila");
                return;
            }
            startActivityForResult(take, slot == 0 ? REQ_CAMERA_1 : REQ_CAMERA_2);
            pendingCameraPath = file.getAbsolutePath();
        } catch (Exception e) {
            pendingCameraPath = null;
            if (file != null) file.delete();
            snack("Camera app nahi mila");
        }
    }

    private void openCrop(int slot) {
        String source = session.source(slot);
        if (source == null) {
            snack("Pehle image add karein");
            return;
        }
        String stale = session.beginRecrop(slot);
        if (stale != null && !stale.equals(source)) deleteQuietly(stale);
        launchCrop(slot, source);
    }

    private void startStagedCrop(int slot, String stagedPath) {
        String stale = session.stageNewSource(slot, stagedPath);
        if (stale != null && !stale.equals(stagedPath)) deleteQuietly(stale);
        launchCrop(slot, stagedPath);
    }

    private void launchCrop(int slot, String source) {
        Intent intent = new Intent(this, CropActivity.class);
        intent.putExtra(EXTRA_SOURCE_PATH, source);
        intent.putExtra(EXTRA_SLOT, slot);
        try {
            startActivityForResult(intent, REQ_CROP);
        } catch (Exception e) {
            String staged = session.discardPendingCrop();
            if (staged != null && !staged.equals(session.source(slot))) deleteQuietly(staged);
            snack("Crop screen nahi khula");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_GALLERY_1 || requestCode == REQ_GALLERY_2) {
            int slot = requestCode == REQ_GALLERY_1 ? 0 : 1;
            if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
            handlePickedUri(slot, data.getData());
            return;
        }

        if (requestCode == REQ_CAMERA_1 || requestCode == REQ_CAMERA_2) {
            int slot = requestCode == REQ_CAMERA_1 ? 0 : 1;
            String cameraPath = pendingCameraPath;
            pendingCameraPath = null;
            File file = cameraPath == null ? null : new File(cameraPath);
            if (resultCode != RESULT_OK) {
                if (file != null && file.exists()) file.delete();
                return;
            }
            if (file == null || !file.exists()) {
                snack("Image load nahi hui");
                return;
            }
            handleCameraFile(slot, file);
            return;
        }

        if (requestCode == REQ_CROP) {
            if (resultCode != RESULT_OK || data == null) {
                String staged = session.discardPendingCrop();
                if (staged != null) deleteQuietly(staged);
                return;
            }
            String newPath = data.getStringExtra(EXTRA_CROPPED_PATH);
            if (newPath == null || newPath.isEmpty()) {
                String staged = session.discardPendingCrop();
                if (staged != null) deleteQuietly(staged);
                return;
            }
            SlotSession.Commit commit = session.commitCrop(newPath);
            if (commit == null) {
                deleteQuietly(newPath);
                return;
            }
            for (String path : commit.pathsToDelete) deleteQuietly(path);
            refreshSlots();
        }
    }

    private void handlePickedUri(int slot, Uri uri) {
        Bitmap bmp = null;
        String tempPath = null;
        try {
            bmp = ImageUtils.decodeUri(this, uri, 2048);
            tempPath = ImageUtils.saveTempPng(this, bmp, "src" + (slot + 1));
            bmp.recycle();
            bmp = null;
            startStagedCrop(slot, tempPath);
        } catch (Exception e) {
            if (bmp != null) bmp.recycle();
            if (tempPath != null) deleteQuietly(tempPath);
            snack("Image load nahi hui");
        }
    }

    private void handleCameraFile(int slot, File file) {
        Bitmap bmp = null;
        String tempPath = null;
        try {
            bmp = ImageUtils.decodeFile(file.getAbsolutePath(), 2048);
            tempPath = ImageUtils.saveTempPng(this, bmp, "src" + (slot + 1));
            bmp.recycle();
            bmp = null;
            file.delete();
            startStagedCrop(slot, tempPath);
        } catch (Exception e) {
            if (bmp != null) bmp.recycle();
            if (tempPath != null) deleteQuietly(tempPath);
            file.delete();
            snack("Image load nahi hui");
        }
    }

    private void removeSlot(int slot) {
        for (String path : session.removeSlot(slot)) deleteQuietly(path);
        refreshSlots();
    }

    private void refreshSlots() {
        for (int i = 0; i < 2; i++) {
            boolean hasSource = session.source(i) != null;
            boolean hasCropped = session.cropped(i) != null;

            int[] dims = new int[2];
            Bitmap thumb = null;
            if (hasCropped) thumb = decodeThumb(session.cropped(i), dims);
            if (hasCropped && thumb == null) {
                String bad = session.clearCropped(i);
                if (bad != null) deleteQuietly(bad);
                hasCropped = false;
            }

            if (thumb != null) {
                thumbs[i].setImageBitmap(thumb);
                if (thumbBitmaps[i] != null && thumbBitmaps[i] != thumb) {
                    thumbBitmaps[i].recycle();
                }
                thumbBitmaps[i] = thumb;
                thumbs[i].setVisibility(View.VISIBLE);
                empties[i].setVisibility(View.GONE);
            } else {
                thumbs[i].setImageDrawable(null);
                if (thumbBitmaps[i] != null) {
                    thumbBitmaps[i].recycle();
                    thumbBitmaps[i] = null;
                }
                thumbs[i].setVisibility(View.GONE);
                empties[i].setVisibility(View.VISIBLE);
            }

            if (hasCropped) {
                if (dims[0] > 0 && dims[1] > 0) {
                    statuses[i].setText(slotInfoText(dims[0], dims[1]));
                } else {
                    statuses[i].setText(R.string.slot_ready);
                }
            } else {
                statuses[i].setText(R.string.slot_empty_status);
            }

            setVisible(btnGallery[i], !hasSource);
            setVisible(btnCamera[i], !hasSource);
            setVisible(btnCrop[i], hasSource);
            setVisible(btnReplace[i], hasSource);
            setVisible(btnRemove[i], hasCropped);
        }

        boolean anyCropped = session.hasAnyCropped();
        btnArrange.setEnabled(anyCropped);
        btnArrange.setAlpha(anyCropped ? 1f : 0.45f);
        btnArrange.setText(R.string.btn_arrange);
    }

    private String slotInfoText(int width, int height) {
        int orientationRes;
        if (width > height) {
            orientationRes = R.string.orientation_landscape;
        } else if (height > width) {
            orientationRes = R.string.orientation_portrait;
        } else {
            orientationRes = R.string.orientation_square;
        }
        return getString(R.string.slot_status_info,
                getString(orientationRes), width, height);
    }

    private Bitmap decodeThumb(String path, int[] dims) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            dims[0] = bounds.outWidth;
            dims[1] = bounds.outHeight;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = ImageMath.sampleSizeFor(bounds.outWidth, bounds.outHeight, 512);
            return BitmapFactory.decodeFile(path, opts);
        } catch (Exception e) {
            return null;
        }
    }

    private static void setVisible(View v, boolean visible) {
        if (v != null) v.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private static void deleteQuietly(String path) {
        if (path == null) return;
        try {
            File f = new File(path);
            if (f.exists()) f.delete();
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (isFinishing()) {
            for (int i = 0; i < 2; i++) {
                if (thumbs[i] != null) thumbs[i].setImageDrawable(null);
                if (thumbBitmaps[i] != null) {
                    thumbBitmaps[i].recycle();
                    thumbBitmaps[i] = null;
                }
            }
            ImageUtils.clearSession(this);
        }
    }
}
