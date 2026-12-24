package com.nikhilyadav.passbookmaker.idpdf;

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

    private final String[] sourcePath = new String[2];
    private final String[] croppedPath = new String[2];

    private File pendingCameraFile;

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
        if (savedInstanceState != null) restoreSlotState(savedInstanceState);
        refreshSlots();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putStringArray(STATE_SOURCE, sourcePath);
        outState.putStringArray(STATE_CROPPED, croppedPath);
    }

    private void restoreSlotState(Bundle state) {
        String[] savedSource = state.getStringArray(STATE_SOURCE);
        String[] savedCropped = state.getStringArray(STATE_CROPPED);
        for (int i = 0; i < 2; i++) {
            if (savedSource != null && i < savedSource.length && savedSource[i] != null
                    && new File(savedSource[i]).exists()) {
                sourcePath[i] = savedSource[i];
            }
            if (savedCropped != null && i < savedCropped.length && savedCropped[i] != null
                    && new File(savedCropped[i]).exists()) {
                croppedPath[i] = savedCropped[i];
            }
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
                    launchGallery(slot);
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
                if (!hasAnyCropped()) return;
                Intent arrange = new Intent(IdPdfActivity.this, ArrangeActivity.class);
                arrange.putExtra(ArrangeActivity.EXTRA_FRONT_PATH, croppedPath[0]);
                arrange.putExtra(ArrangeActivity.EXTRA_BACK_PATH, croppedPath[1]);
                startActivity(arrange);
            }
        });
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
            pendingCameraFile = file;
            startActivityForResult(take, slot == 0 ? REQ_CAMERA_1 : REQ_CAMERA_2);
        } catch (Exception e) {
            if (file != null) file.delete();
            snack("Camera app nahi mila");
        }
    }

    private void openCrop(int slot) {
        if (sourcePath[slot] == null) {
            snack("Pehle image add karein");
            return;
        }
        Intent intent = new Intent(this, CropActivity.class);
        intent.putExtra(EXTRA_SOURCE_PATH, sourcePath[slot]);
        intent.putExtra(EXTRA_SLOT, slot);
        startActivityForResult(intent, REQ_CROP);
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
            File file = pendingCameraFile;
            pendingCameraFile = null;
            if (resultCode != RESULT_OK || file == null) {
                if (file != null) file.delete();
                return;
            }
            if (!file.exists()) {
                snack("Image load nahi hui");
                return;
            }
            handleCameraFile(slot, file);
            return;
        }

        if (requestCode == REQ_CROP) {
            if (resultCode != RESULT_OK || data == null) return;
            String newPath = data.getStringExtra(EXTRA_CROPPED_PATH);
            int slot = data.getIntExtra(EXTRA_SLOT, -1);
            if (slot < 0 || slot > 1 || newPath == null || newPath.isEmpty()) return;
            String old = croppedPath[slot];
            if (old != null && !old.equals(newPath)) deleteQuietly(old);
            croppedPath[slot] = newPath;
            refreshSlots();
        }
    }

    private void handlePickedUri(int slot, Uri uri) {
        Bitmap bmp = null;
        try {
            bmp = ImageUtils.decodeUri(this, uri, 2048);
            String path = ImageUtils.saveTempPng(this, bmp, "src" + (slot + 1));
            bmp.recycle();
            bmp = null;
            replaceSource(slot, path);
            openCrop(slot);
        } catch (Exception e) {
            if (bmp != null) bmp.recycle();
            snack("Image load nahi hui");
        }
    }

    private void handleCameraFile(int slot, File file) {
        Bitmap bmp = null;
        try {
            bmp = ImageUtils.decodeFile(file.getAbsolutePath(), 2048);
            String path = ImageUtils.saveTempPng(this, bmp, "src" + (slot + 1));
            bmp.recycle();
            bmp = null;
            file.delete();
            replaceSource(slot, path);
            openCrop(slot);
        } catch (Exception e) {
            if (bmp != null) bmp.recycle();
            file.delete();
            snack("Image load nahi hui");
        }
    }

    private void replaceSource(int slot, String newSource) {
        String oldSource = sourcePath[slot];
        String oldCropped = croppedPath[slot];
        if (oldSource != null && !oldSource.equals(newSource)) deleteQuietly(oldSource);
        if (oldCropped != null && !oldCropped.equals(newSource)) deleteQuietly(oldCropped);
        sourcePath[slot] = newSource;
        croppedPath[slot] = null;
        refreshSlots();
    }

    private void removeSlot(int slot) {
        String src = sourcePath[slot];
        String crop = croppedPath[slot];
        sourcePath[slot] = null;
        croppedPath[slot] = null;
        if (src != null && !src.equals(crop)) deleteQuietly(src);
        if (crop != null) deleteQuietly(crop);
        refreshSlots();
    }

    private boolean hasAnyCropped() {
        return croppedPath[0] != null || croppedPath[1] != null;
    }

    private void refreshSlots() {
        boolean anyCropped = false;
        for (int i = 0; i < 2; i++) {
            boolean hasSource = sourcePath[i] != null;
            boolean hasCropped = croppedPath[i] != null;
            if (hasCropped) anyCropped = true;

            Bitmap thumb = null;
            if (hasCropped) thumb = decodeThumb(croppedPath[i]);
            if (hasCropped && thumb == null) {
                croppedPath[i] = null;
                hasCropped = false;
                anyCropped = hasAnyCropped();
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

            statuses[i].setText(hasCropped ? R.string.slot_ready : R.string.slot_empty_status);
            setVisible(btnGallery[i], !hasSource);
            setVisible(btnCamera[i], !hasSource);
            setVisible(btnCrop[i], hasSource);
            setVisible(btnReplace[i], hasSource);
            setVisible(btnRemove[i], hasCropped);
        }

        // Recompute after any failed thumbnail decode above.
        anyCropped = hasAnyCropped();
        btnArrange.setEnabled(anyCropped);
        btnArrange.setAlpha(anyCropped ? 1f : 0.45f);
        btnArrange.setText(R.string.btn_arrange);
    }

    private Bitmap decodeThumb(String path) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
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
