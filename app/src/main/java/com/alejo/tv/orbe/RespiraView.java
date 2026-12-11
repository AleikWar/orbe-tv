package com.alejo.tv.orbe;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

/** Brillo que "respira" sobre la esfera: se dibuja una vez y solo se anima su opacidad (capa de hardware). */
final class RespiraView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float cx, cy, r;
    private int color;

    RespiraView(Context c, float cx, float cy, float r) {
        super(c);
        this.cx = cx; this.cy = cy; this.r = r;
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    void setColor(int c) {
        color = c;
        p.setShader(new RadialGradient(cx, cy, r, new int[]{(0x55 << 24) | (c & 0xFFFFFF), 0},
                new float[]{0.45f, 1f}, Shader.TileMode.CLAMP));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) { c.drawCircle(cx, cy, r, p); }
}
