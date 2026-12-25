package com.nikhilyadav.passbookmaker.idpdf;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Displays the source image contain-fitted and lets the user drag the crop
 * rectangle or resize it from any of its four corners.
 */
public class CropView extends View {
    public static final float MIN_SIDE = 0.05f;

    private static final int MODE_NONE = 0;
    private static final int MODE_MOVE = 1;
    private static final int MODE_CORNER = 2;

    private Bitmap bitmap;
    private CropRect crop = CropRect.full();

    private final float density;
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint dimPaint = new Paint();
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF dstRect = new RectF();

    private float dispLeft;
    private float dispTop;
    private float dispW;
    private float dispH;

    private int mode = MODE_NONE;
    private int activeCorner = -1;
    private float lastX;
    private float lastY;

    public CropView(Context context) {
        this(context, null);
    }

    public CropView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CropView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = getResources().getDisplayMetrics().density;

        bitmapPaint.setFilterBitmap(true);
        bitmapPaint.setDither(true);

        dimPaint.setStyle(Paint.Style.FILL);
        dimPaint.setColor(0x99000000);

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setColor(0x99FFFFFF);
        gridPaint.setStrokeWidth(Math.max(1f, density));

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(0xFFFFFFFF);
        borderPaint.setStrokeWidth(2f * density);

        handleFill.setStyle(Paint.Style.FILL);
        handleFill.setColor(0xFFFFFFFF);

        handleStroke.setStyle(Paint.Style.STROKE);
        handleStroke.setColor(0x66000000);
        handleStroke.setStrokeWidth(Math.max(1f, density));
    }

    public void setBitmap(Bitmap bmp) {
        bitmap = bmp;
        crop = CropRect.full();
        mode = MODE_NONE;
        activeCorner = -1;
        updateImageRect();
        invalidate();
    }

    private float minSideNormalized() {
        if (bitmap == null || bitmap.isRecycled()) return MIN_SIDE;
        return ImageMath.minCropFraction(bitmap.getWidth(), bitmap.getHeight());
    }

    public Bitmap getBitmap() {
        return bitmap;
    }

    public CropRect getCropRect() {
        return crop == null ? CropRect.full() : crop.copy();
    }

    public void resetCrop() {
        crop = CropRect.full();
        mode = MODE_NONE;
        activeCorner = -1;
        invalidate();
    }

    public void rotateClockwise() {
        if (bitmap == null || bitmap.isRecycled()) return;
        bitmap = ImageUtils.rotateClockwise(bitmap);
        crop = CropRect.full();
        mode = MODE_NONE;
        activeCorner = -1;
        updateImageRect();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            width = Math.round(320f * density);
        }
        if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            height = Math.round(380f * density);
        }
        setMeasuredDimension(Math.max(1, width), Math.max(1, height));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updateImageRect();
    }

    private void updateImageRect() {
        int vw = getWidth();
        int vh = getHeight();
        if (bitmap == null || bitmap.isRecycled() || vw <= 0 || vh <= 0) {
            dispLeft = 0f;
            dispTop = 0f;
            dispW = 0f;
            dispH = 0f;
            return;
        }
        float bw = bitmap.getWidth();
        float bh = bitmap.getHeight();
        float scale = Math.min(vw / bw, vh / bh);
        dispW = bw * scale;
        dispH = bh * scale;
        dispLeft = (vw - dispW) / 2f;
        dispTop = (vh - dispH) / 2f;
    }

    private float cropLeftPx() {
        return dispLeft + crop.left * dispW;
    }

    private float cropTopPx() {
        return dispTop + crop.top * dispH;
    }

    private float cropRightPx() {
        return dispLeft + crop.right * dispW;
    }

    private float cropBottomPx() {
        return dispTop + crop.bottom * dispH;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0xFF0B1220);
        if (bitmap == null || bitmap.isRecycled()) return;
        updateImageRect();
        if (dispW <= 0f || dispH <= 0f) return;

        dstRect.set(dispLeft, dispTop, dispLeft + dispW, dispTop + dispH);
        canvas.drawBitmap(bitmap, null, dstRect, bitmapPaint);

        float vw = getWidth();
        float vh = getHeight();
        float cLeft = cropLeftPx();
        float cTop = cropTopPx();
        float cRight = cropRightPx();
        float cBottom = cropBottomPx();

        // Dark scrim outside the crop rectangle.
        canvas.drawRect(0f, 0f, vw, cTop, dimPaint);
        canvas.drawRect(0f, cBottom, vw, vh, dimPaint);
        canvas.drawRect(0f, cTop, cLeft, cBottom, dimPaint);
        canvas.drawRect(cRight, cTop, vw, cBottom, dimPaint);

        // Rule-of-thirds grid inside the crop.
        float cw = cRight - cLeft;
        float ch = cBottom - cTop;
        canvas.drawLine(cLeft + cw / 3f, cTop, cLeft + cw / 3f, cBottom, gridPaint);
        canvas.drawLine(cLeft + cw * 2f / 3f, cTop, cLeft + cw * 2f / 3f, cBottom, gridPaint);
        canvas.drawLine(cLeft, cTop + ch / 3f, cRight, cTop + ch / 3f, gridPaint);
        canvas.drawLine(cLeft, cTop + ch * 2f / 3f, cRight, cTop + ch * 2f / 3f, gridPaint);

        // White border around the crop.
        canvas.drawRect(cLeft, cTop, cRight, cBottom, borderPaint);

        // Four corner handles, each ~12 dp.
        float half = 6f * density;
        float radius = 3f * density;
        float[][] corners = {
                {cLeft, cTop},
                {cRight, cTop},
                {cLeft, cBottom},
                {cRight, cBottom}
        };
        for (float[] c : corners) {
            canvas.drawRoundRect(c[0] - half, c[1] - half, c[0] + half, c[1] + half,
                    radius, radius, handleFill);
            canvas.drawRoundRect(c[0] - half, c[1] - half, c[0] + half, c[1] + half,
                    radius, radius, handleStroke);
        }
    }

    private int hitCorner(float x, float y) {
        float[] cx = {cropLeftPx(), cropRightPx(), cropLeftPx(), cropRightPx()};
        float[] cy = {cropTopPx(), cropTopPx(), cropBottomPx(), cropBottomPx()};
        int[] corners = {CropMath.TL, CropMath.TR, CropMath.BL, CropMath.BR};
        float slop = 24f * density;
        float bestDist = Float.MAX_VALUE;
        int best = -1;
        for (int i = 0; i < 4; i++) {
            float dx = x - cx[i];
            float dy = y - cy[i];
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d <= slop && d < bestDist) {
                bestDist = d;
                best = corners[i];
            }
        }
        return best;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (bitmap == null || bitmap.isRecycled() || dispW <= 0f || dispH <= 0f) {
            return super.onTouchEvent(event);
        }
        float x = event.getX();
        float y = event.getY();

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                int corner = hitCorner(x, y);
                if (corner != -1) {
                    mode = MODE_CORNER;
                    activeCorner = corner;
                    lastX = x;
                    lastY = y;
                    return true;
                }
                if (x >= cropLeftPx() && x <= cropRightPx()
                        && y >= cropTopPx() && y <= cropBottomPx()) {
                    mode = MODE_MOVE;
                    lastX = x;
                    lastY = y;
                    return true;
                }
                mode = MODE_NONE;
                activeCorner = -1;
                return true;

            case MotionEvent.ACTION_MOVE:
                if (mode == MODE_CORNER) {
                    float nx = (x - dispLeft) / dispW;
                    float ny = (y - dispTop) / dispH;
                    crop = CropMath.resizeCorner(crop, activeCorner, nx, ny, minSideNormalized());
                    lastX = x;
                    lastY = y;
                    invalidate();
                    return true;
                }
                if (mode == MODE_MOVE) {
                    float dx = (x - lastX) / dispW;
                    float dy = (y - lastY) / dispH;
                    crop = CropMath.move(crop, dx, dy, minSideNormalized());
                    lastX = x;
                    lastY = y;
                    invalidate();
                    return true;
                }
                return true;

            case MotionEvent.ACTION_UP:
                if (mode != MODE_NONE) {
                    mode = MODE_NONE;
                    activeCorner = -1;
                    performClick();
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                mode = MODE_NONE;
                activeCorner = -1;
                return true;

            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
