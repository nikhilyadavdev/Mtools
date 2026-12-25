package com.nikhilyadav.passbookmaker.passbook;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import com.nikhilyadav.passbookmaker.util.A4;

/**
 * Live A4 passbook preview. Keeps the page aspect ratio (210:297) and draws
 * the renderer output with guides so the user can see the 8.5 cm limit.
 */
public class PassbookPreviewView extends View {
    private PassbookLayout layout;
    private Bitmap watermark;
    private Typeface mono;
    private boolean assetsLoaded;
    private boolean showWatermark;

    private final Paint pagePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint();
    private final RectF pageRect = new RectF();
    private final float density;

    public PassbookPreviewView(Context context) {
        this(context, null);
    }

    public PassbookPreviewView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public PassbookPreviewView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = getResources().getDisplayMetrics().density;
        pagePaint.setStyle(Paint.Style.FILL);
        pagePaint.setColor(Color.WHITE);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(0xFFE2E8F0);
        borderPaint.setStrokeWidth(Math.max(1f, density));
    }

    public void setLayout(PassbookLayout layout) {
        this.layout = layout;
        invalidate();
    }

    /** Shows or hides the bank watermark/logo in the live preview. */
    public void setShowWatermark(boolean show) {
        if (this.showWatermark == show) return;
        this.showWatermark = show;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int width;
        if (widthMode == MeasureSpec.UNSPECIFIED) {
            width = Math.round(240f * density);
        } else {
            width = widthSize;
        }
        if (width <= 0) width = Math.round(240f * density);
        int height = Math.round(width * A4.HEIGHT_MM / A4.WIDTH_MM);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);
        if (heightMode == MeasureSpec.AT_MOST) {
            height = Math.min(height, heightSize);
        } else if (heightMode == MeasureSpec.EXACTLY) {
            height = heightSize;
        }
        setMeasuredDimension(width, Math.max(1, height));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (layout == null) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (!assetsLoaded) {
            watermark = PassbookPageRenderer.loadWatermark(getContext());
            mono = PassbookPageRenderer.loadTypeface(getContext());
            assetsLoaded = true;
        }

        float inset = Math.max(1f, density * 0.5f);
        float radius = 3f * density;
        pageRect.set(inset, inset, w - inset, h - inset);
        canvas.drawRoundRect(pageRect, radius, radius, pagePaint);

        canvas.save();
        canvas.clipRect(pageRect);
        float pxPerMm = Math.min(pageRect.width() / A4.WIDTH_MM,
                pageRect.height() / A4.HEIGHT_MM);
        float drawW = A4.WIDTH_MM * pxPerMm;
        float drawH = A4.HEIGHT_MM * pxPerMm;
        float offsetX = pageRect.left + (pageRect.width() - drawW) / 2f;
        float offsetY = pageRect.top + (pageRect.height() - drawH) / 2f;
        canvas.translate(offsetX, offsetY);
        canvas.scale(pxPerMm, pxPerMm);
        PassbookPageRenderer.draw(canvas, layout, textPaint,
                showWatermark ? watermark : null, mono, true);
        canvas.restore();

        canvas.drawRoundRect(pageRect, radius, radius, borderPaint);
    }
}
