package com.nikhilyadav.passbookmaker.idpdf;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;

import com.nikhilyadav.passbookmaker.util.A4;

import java.util.List;
import java.util.Locale;

/**
 * A4 arrange canvas: draws placed images in page millimetres and supports
 * selection, drag-to-move and corner resize with an aspect-preserving handle.
 */
public class ArrangeView extends View {
    private static final int MODE_NONE = 0;
    private static final int MODE_MOVE = 1;
    private static final int MODE_RESIZE = 2;

    private static final int COLOR_BLUE = 0xFF2563EB;
    private static final int COLOR_CHIP_BG = 0xFF1D4ED8;
    private static final int COLOR_BG = 0xFFF4F7FB;

    private List<PlacedImage> items;
    private List<Bitmap> bitmaps;
    private int selected = -1;
    private Runnable selectionListener;

    private final float density;
    private final Paint bgPaint = new Paint();
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pagePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chipBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint chipText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pageRect = new RectF();
    private final RectF dst = new RectF();

    private float pageLeft;
    private float pageTop;
    private float pageW;
    private float pageH;
    private float pxPerMm = 1f;

    private int mode = MODE_NONE;
    private int activeCorner = -1;
    private PlacedImage dragItem;
    private float dragOffsetX;
    private float dragOffsetY;

    public ArrangeView(Context context) {
        this(context, null);
    }

    public ArrangeView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ArrangeView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = getResources().getDisplayMetrics().density;

        bgPaint.setColor(COLOR_BG);
        bgPaint.setStyle(Paint.Style.FILL);

        shadowPaint.setColor(0x2417212E);
        shadowPaint.setStyle(Paint.Style.FILL);

        pagePaint.setColor(0xFFFFFFFF);
        pagePaint.setStyle(Paint.Style.FILL);

        bitmapPaint.setFilterBitmap(true);
        bitmapPaint.setDither(true);

        borderPaint.setColor(COLOR_BLUE);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1.5f * density);

        handleFill.setColor(0xFFFFFFFF);
        handleFill.setStyle(Paint.Style.FILL);

        handleStroke.setColor(COLOR_BLUE);
        handleStroke.setStyle(Paint.Style.STROKE);
        handleStroke.setStrokeWidth(1.5f * density);

        chipBg.setColor(COLOR_CHIP_BG);
        chipBg.setStyle(Paint.Style.FILL);

        chipText.setColor(0xFFFFFFFF);
        chipText.setTextSize(11f * density);
        chipText.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        chipText.setTextAlign(Paint.Align.LEFT);
        chipText.setAntiAlias(true);
    }

    public void setContent(List<PlacedImage> items, List<Bitmap> bitmaps) {
        this.items = items;
        this.bitmaps = bitmaps;
        this.selected = -1;
        this.mode = MODE_NONE;
        this.activeCorner = -1;
        this.dragItem = null;
        updatePageRect();
        invalidate();
    }

    /** Swaps the preview bitmaps without resetting the arranged layout/selection. */
    public void setBitmaps(List<Bitmap> bitmaps) {
        this.bitmaps = bitmaps;
        this.mode = MODE_NONE;
        this.activeCorner = -1;
        this.dragItem = null;
        if (items != null && selected >= items.size()) selected = -1;
        invalidate();
    }

    public void notifyContentChanged() {
        if (items != null && selected >= items.size()) selected = -1;
        updatePageRect();
        invalidate();
        notifySelection();
    }

    public void setOnSelectionListener(Runnable listener) {
        this.selectionListener = listener;
    }

    public int getSelectedIndex() {
        return selected;
    }

    private void notifySelection() {
        if (selectionListener != null) selectionListener.run();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = MeasureSpec.getSize(heightMeasureSpec);
        if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            width = Math.round(320f * density);
        }
        if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) {
            height = Math.round(420f * density);
        }
        setMeasuredDimension(Math.max(1, width), Math.max(1, height));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updatePageRect();
    }

    private void updatePageRect() {
        int vw = getWidth();
        int vh = getHeight();
        if (vw <= 0 || vh <= 0) {
            pageLeft = 0f;
            pageTop = 0f;
            pageW = 0f;
            pageH = 0f;
            pxPerMm = 1f;
            return;
        }
        float padH = 12f * density;
        float padV = 10f * density;
        float availW = Math.max(1f, vw - 2f * padH);
        float availH = Math.max(1f, vh - 2f * padV);
        pxPerMm = Math.min(availW / A4.WIDTH_MM, availH / A4.HEIGHT_MM);
        pageW = A4.WIDTH_MM * pxPerMm;
        pageH = A4.HEIGHT_MM * pxPerMm;
        pageLeft = (vw - pageW) / 2f;
        pageTop = (vh - pageH) / 2f;
        pageRect.set(pageLeft, pageTop, pageLeft + pageW, pageTop + pageH);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawRect(0f, 0f, getWidth(), getHeight(), bgPaint);
        updatePageRect();
        if (pageW <= 0f || pageH <= 0f) return;

        float offset = 2f * density;
        canvas.drawRect(pageLeft + offset * 0.5f, pageTop + offset,
                pageLeft + pageW + offset * 0.5f, pageTop + pageH + offset, shadowPaint);
        canvas.drawRect(pageRect, pagePaint);

        if (items == null || bitmaps == null) return;

        canvas.save();
        canvas.clipRect(pageRect);
        int count = Math.min(items.size(), bitmaps.size());
        for (int i = 0; i < count; i++) {
            PlacedImage p = items.get(i);
            Bitmap bmp = bitmaps.get(i);
            if (p == null || bmp == null || bmp.isRecycled()) continue;
            dst.set(
                    pageLeft + p.xMm * pxPerMm,
                    pageTop + p.yMm * pxPerMm,
                    pageLeft + (p.xMm + p.wMm) * pxPerMm,
                    pageTop + (p.yMm + p.hMm) * pxPerMm);
            canvas.drawBitmap(bmp, null, dst, bitmapPaint);
        }
        canvas.restore();

        if (selected >= 0 && selected < count) {
            PlacedImage p = items.get(selected);
            if (p != null) drawSelection(canvas, p);
        }
    }

    private void drawSelection(Canvas canvas, PlacedImage p) {
        float l = pageLeft + p.xMm * pxPerMm;
        float t = pageTop + p.yMm * pxPerMm;
        float r = pageLeft + (p.xMm + p.wMm) * pxPerMm;
        float b = pageTop + (p.yMm + p.hMm) * pxPerMm;

        canvas.drawRect(l, t, r, b, borderPaint);

        float half = 6f * density;
        float radius = 2f * density;
        float[][] corners = {{l, t}, {r, t}, {l, b}, {r, b}};
        for (float[] c : corners) {
            canvas.drawRoundRect(c[0] - half, c[1] - half, c[0] + half, c[1] + half,
                    radius, radius, handleFill);
            canvas.drawRoundRect(c[0] - half, c[1] - half, c[0] + half, c[1] + half,
                    radius, radius, handleStroke);
        }

        String label = String.format(Locale.US, "%.0f × %.0f mm", p.wMm, p.hMm);
        float padH = 8f * density;
        float textW = chipText.measureText(label);
        float chipW = textW + 2f * padH;
        float chipH = 18f * density;
        float chipX = l;
        float chipY = b + 4f * density;
        if (chipY + chipH > pageRect.bottom - 2f * density) {
            chipY = t - 4f * density - chipH;
        }
        chipX = clamp(chipX, pageLeft, Math.max(pageLeft, pageRect.right - chipW));
        chipY = clamp(chipY, 0f, Math.max(0f, getHeight() - chipH));

        float radiusChip = 4f * density;
        canvas.drawRoundRect(chipX, chipY, chipX + chipW, chipY + chipH,
                radiusChip, radiusChip, chipBg);
        float baseline = chipY + chipH / 2f
                - (chipText.descent() + chipText.ascent()) / 2f;
        canvas.drawText(label, chipX + padH, baseline, chipText);
    }

    private float toMmX(float px) {
        return (px - pageLeft) / pxPerMm;
    }

    private float toMmY(float py) {
        return (py - pageTop) / pxPerMm;
    }

    private float handleSlopMm() {
        return Math.max(8f, (24f * density) / Math.max(0.001f, pxPerMm));
    }

    private int hitSelectedCorner(PlacedImage p, float xMm, float yMm) {
        int[] corners = {ArrangeMath.TL, ArrangeMath.TR, ArrangeMath.BL, ArrangeMath.BR};
        float slop = handleSlopMm();
        int best = -1;
        float bestDist = Float.MAX_VALUE;
        for (int corner : corners) {
            float cx = cornerX(p, corner);
            float cy = cornerY(p, corner);
            float dx = xMm - cx;
            float dy = yMm - cy;
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d <= slop && d < bestDist) {
                bestDist = d;
                best = corner;
            }
        }
        return best;
    }

    private static float cornerX(PlacedImage p, int corner) {
        return (corner == ArrangeMath.TR || corner == ArrangeMath.BR)
                ? p.xMm + p.wMm : p.xMm;
    }

    private static float cornerY(PlacedImage p, int corner) {
        return (corner == ArrangeMath.BL || corner == ArrangeMath.BR)
                ? p.yMm + p.hMm : p.yMm;
    }

    private int topmostItemAt(float xMm, float yMm) {
        if (items == null) return -1;
        for (int i = items.size() - 1; i >= 0; i--) {
            PlacedImage p = items.get(i);
            if (p == null) continue;
            if (xMm >= p.xMm && xMm <= p.xMm + p.wMm
                    && yMm >= p.yMm && yMm <= p.yMm + p.hMm) {
                return i;
            }
        }
        return -1;
    }

    private void disallowParent(boolean disallow) {
        ViewParent parent = getParent();
        if (parent != null) parent.requestDisallowInterceptTouchEvent(disallow);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (items == null || items.isEmpty() || pageW <= 0f || pageH <= 0f) {
            return super.onTouchEvent(event);
        }
        float xMm = toMmX(event.getX());
        float yMm = toMmY(event.getY());

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                if (selected >= 0 && selected < items.size()) {
                    PlacedImage sel = items.get(selected);
                    int corner = hitSelectedCorner(sel, xMm, yMm);
                    if (corner != -1) {
                        mode = MODE_RESIZE;
                        activeCorner = corner;
                        dragItem = sel;
                        disallowParent(true);
                        notifySelection();
                        return true;
                    }
                }
                int hit = topmostItemAt(xMm, yMm);
                if (hit >= 0) {
                    selected = hit;
                    PlacedImage p = items.get(hit);
                    mode = MODE_MOVE;
                    activeCorner = -1;
                    dragItem = p;
                    dragOffsetX = xMm - p.xMm;
                    dragOffsetY = yMm - p.yMm;
                    disallowParent(true);
                    notifySelection();
                    invalidate();
                    return true;
                }
                selected = -1;
                mode = MODE_NONE;
                activeCorner = -1;
                dragItem = null;
                notifySelection();
                invalidate();
                return true;
            }

            case MotionEvent.ACTION_MOVE: {
                if (mode == MODE_MOVE && dragItem != null) {
                    ArrangeMath.moveTo(dragItem, xMm - dragOffsetX, yMm - dragOffsetY);
                    notifySelection();
                    invalidate();
                    return true;
                }
                if (mode == MODE_RESIZE && dragItem != null) {
                    ArrangeMath.resizeCorner(dragItem, activeCorner, xMm, yMm);
                    notifySelection();
                    invalidate();
                    return true;
                }
                return true;
            }

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                boolean wasDragging = mode != MODE_NONE;
                mode = MODE_NONE;
                activeCorner = -1;
                dragItem = null;
                if (wasDragging) {
                    disallowParent(false);
                    notifySelection();
                    invalidate();
                }
                return true;
            }

            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private static float clamp(float v, float lo, float hi) {
        if (hi < lo) return lo;
        return Math.max(lo, Math.min(hi, v));
    }
}
