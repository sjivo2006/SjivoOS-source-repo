// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

public class PanelView extends SurfaceView implements SurfaceHolder.Callback {
    private Bitmap currentBitmap;
    private final Rect srcRect = new Rect();
    private final Rect dstRect = new Rect();

    public PanelView(Context context) { super(context); init(); }
    public PanelView(Context context, AttributeSet attrs) { super(context, attrs); init(); }
    public PanelView(Context context, AttributeSet attrs, int defStyleAttr) { super(context, attrs, defStyleAttr); init(); }
    private void init() { getHolder().addCallback(this); }
    public synchronized void updateBitmap(Bitmap bitmap) { this.currentBitmap = bitmap; drawFrame(); }
    public synchronized void layoutByFrameSize() { requestLayout(); }
    public synchronized void onLayerShown() { invalidate(); }
    private void drawFrame() {
        SurfaceHolder holder = getHolder();
        if (holder == null || !holder.getSurface().isValid()) return;
        Canvas canvas = null;
        try {
            canvas = holder.lockCanvas();
            if (canvas != null && currentBitmap != null && !currentBitmap.isRecycled()) {
                canvas.drawColor(Color.BLACK);
                srcRect.set(0, 0, currentBitmap.getWidth(), currentBitmap.getHeight());
                dstRect.set(0, 0, getWidth(), getHeight());
                canvas.drawBitmap(currentBitmap, srcRect, dstRect, null);
            }
        } finally { if (canvas != null) holder.unlockCanvasAndPost(canvas); }
    }
    @Override public void surfaceCreated(SurfaceHolder holder) { drawFrame(); }
    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) { drawFrame(); }
    @Override public void surfaceDestroyed(SurfaceHolder holder) {}
}
