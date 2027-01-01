package com.shixing.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

final class Sky extends View {
    static final String[] NAMES = {"白羊座","金牛座","双子座","巨蟹座","狮子座","处女座",
            "天秤座","天蝎座","射手座","摩羯座","水瓶座","双鱼座"};
    // Stylized paths, six reward points for each sign.
    private static final int[][] POINTS = {
        {8,66,25,47,51,31,76,32,88,46,90,68},
        {6,12,30,38,50,78,68,45,79,33,93,9},
        {12,74,34,51,42,15,69,24,57,59,82,82},
        {10,77,36,53,42,46,53,10,56,48,90,70},
        {9,75,36,49,69,57,58,31,69,11,87,24},
        {10,45,28,65,47,48,42,16,67,42,89,76},
        {11,76,24,36,52,12,80,39,86,77,55,57},
        {10,52,18,76,45,80,62,49,75,26,91,20},
        {13,59,33,37,51,12,68,43,85,80,43,71},
        {9,23,28,45,52,60,91,25,61,81,31,74},
        {7,48,24,22,41,49,62,33,72,64,92,76},
        {10,52,18,29,30,49,49,80,68,47,87,16}
    };
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float[] dots = new float[420 * 3];
    private final float density;
    private final long start = SystemClock.elapsedRealtime();
    private Shader base, haze, sea, ribbon, glow, streak;
    private final Path near = new Path(), far = new Path();
    private int earned, index;
    private float horizon;
    private boolean active;

    Sky(Context c) {
        super(c);
        density = getResources().getDisplayMetrics().density;
        Random r = new Random(81);
        for (int i = 0; i < dots.length; i++) dots[i] = r.nextFloat();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setStars(int count, int sign) {
        earned = count;
        index = sign;
        invalidate();
    }

    void animateSky(boolean enabled) {
        active = enabled;
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        horizon = h * .57f;
        base = new LinearGradient(0, 0, 0, horizon, new int[]{
                0xff050c20,0xff0e2041,0xff273d6a,0xff73659a,0xfff8a99a},
                new float[]{0,.34f,.68f,.90f,1},Shader.TileMode.CLAMP);
        haze = new RadialGradient(w*.7f,horizon*.86f,w*.66f,0x656662e1,0x006662e1,Shader.TileMode.CLAMP);
        sea = new LinearGradient(0,horizon,0,h,
                new int[]{0xff6f6998,0xff1c3351,0xff0b162e,0xff080e22},
                new float[]{0,.14f,.34f,1},Shader.TileMode.CLAMP);
        ribbon = new LinearGradient(0,0,w,0,new int[]{0x0043bdb6,0x3054e8ca,0x7c72fce0,
                0x3764d4fa,0x5543ebc2,0x00926afa},null,Shader.TileMode.CLAMP);
        glow = new RadialGradient(0,0,20*density,new int[]{0xfffff0c5,0x7affcf8b,0x00ffbd8c},
                new float[]{0,.21f,1},Shader.TileMode.CLAMP);
        streak = new LinearGradient(0,0,78*density,30*density,0x00f6fff7,0xfff6fff7,Shader.TileMode.CLAMP);
        ridge(far, w, .11f, 327);
        ridge(near, w, .068f, 739);
    }

    private void ridge(Path line, float w, float amplitude, int seed) {
        line.reset();
        line.moveTo(0,horizon+1);
        Random r = new Random(seed);
        for(int i=0;i<=150;i++) {
            float u=i/150f;
            double y = Math.abs(u-.61)*1.8*(1+.22*Math.sin(25*u+seed)+.18*Math.sin(56*u+seed))
                    + r.nextFloat()*.11 + .028;
            line.lineTo(u*w, horizon-(float)y*horizon*amplitude);
        }
        line.lineTo(w,horizon+1);
        line.close();
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight(), z = horizon, d = density;
        if (w < 1 || z < 1) return;
        float t=(SystemClock.elapsedRealtime()-start)*.001f;
        p.setStyle(Paint.Style.FILL);
        p.setAlpha(255);
        p.setShader(base);
        canvas.drawRect(0,0,w,z+1,p);
        p.setShader(haze);
        canvas.drawRect(0,0,w,z,p);
        p.setShader(null);
        for(int i=0;i<dots.length;i+=3) {
            float x = dots[i]*w, y = dots[i+1]*z, r = dots[i+2];
            int alpha = (int)((85+65*Math.sin(t*1.3+i))*(.5+.5*r));
            p.setColor(Color.argb(alpha,209,233,255));
            canvas.drawCircle(x,y,(.3f+.78f*r*r)*d,p);
        }
        p.setShader(ribbon);
        p.setStrokeWidth(1.45f*d);
        for(int i=0;i<72;i++) {
            float v=i/72f;
            p.setAlpha((int)(4+29*Math.pow(1-v,2)));
            path.reset();
            for(int j=0;j<=60;j++) {
                float u=j/60f;
                float y=z*(.776f-.188f*u-.235f*v +
                        (float)(.069*Math.sin(6*u+t*.25+v*.6)+.036*Math.sin(11*u-t*.21-v*.4)));
                if(j==0) path.moveTo(0,y); else path.lineTo(u*w,y);
            }
            p.setStyle(Paint.Style.STROKE);
            canvas.drawPath(path,p);
        }
        p.setAlpha(255);
        float phase=(t%12)/1.5f;
        if (phase<1) {
            canvas.save();
            canvas.translate((phase*.9f-.2f)*w, .14f*z+phase*.26f*z);
            p.setShader(streak);
            p.setAlpha((int)(255*Math.sin(phase*Math.PI)));
            p.setStrokeWidth(1.15f*d);
            canvas.drawLine(0,0,78*d,30*d,p);
            canvas.restore();
        }
        p.setAlpha(255);
        p.setStyle(Paint.Style.FILL);
        p.setShader(sea);
        canvas.drawRect(0,z,w,h,p);
        p.setShader(null);
        p.setColor(0xff414872);
        canvas.drawPath(far,p);
        p.setColor(0xff182943);
        canvas.drawPath(near,p);
        for(int i=0;i<390;i+=3) {
            float y=dots[i+1], x=.61f+(dots[i]-.5f)*(.15f+y*.72f);
            float at=z+(h-z)*.25f*y*y;
            p.setStrokeWidth((.4f+y*.65f)*d);
            p.setColor(Color.argb((int)((1-y)*100),255,202,173));
            float a=x*w+(float)Math.sin(i+t)*2*d;
            canvas.drawLine(a,at,a+(3+dots[i+2]*20)*d,at,p);
        }
        // Additional earned stars stay in a fixed position as the collection grows.
        for (int i = 0; i < Math.min(earned, 360); i++) {
            int j = (i*239 % 420)*3;
            float x = w*(.04f+.92f*dots[j]), y = z*(.18f+.70f*dots[j+1]);
            p.setColor(0xcdffeac3);
            canvas.drawCircle(x,y,d*(1.1f+.42f*dots[j+2]),p);
        }
        drawSign(canvas,w,z,d,t);
        if (active && isShown() && ValueAnimator.areAnimatorsEnabled()) postInvalidateDelayed(50);
    }

    private void drawSign(Canvas c,float w,float z,float d,float t) {
        int count=Math.max(0,Math.min(6,earned-index*6));
        float span=Math.min(w*.72f,z*.76f);
        float dx=(w-span)*.5f, dy=z*.318f;
        int[] points=POINTS[index];
        float lastX=0,lastY=0;
        for (int j=0;j<6;j++) {
            float x=dx+points[2*j]*span/100f;
            float y=dy+points[2*j+1]*z*.0043f;
            if(j>0) {
                p.setStrokeWidth(.95f*d);
                p.setColor(j<count ? 0xdafae1ab : 0x50caddee);
                c.drawLine(lastX,lastY,x,y,p);
            }
            lastX=x;
            lastY=y;
        }
        for(int j=0;j<6;j++) {
            float x=dx+points[2*j]*span/100f, y=dy+points[2*j+1]*z*.0043f;
            c.save();
            c.translate(x,y);
            if (j<count) {
                float s=1+(float)Math.sin(t*1.6+j)*.12f;
                c.scale(s,s);
                p.setColor(0xffffffff);
                p.setShader(glow);
                c.drawCircle(0,0,20*d,p);
                p.setShader(null);
                p.setColor(0xfffff5de);
                p.setStrokeWidth(1.1f*d);
                c.drawLine(-6*d,0,6*d,0,p);
                c.drawLine(0,-8*d,0,8*d,p);
                c.drawCircle(0,0,2.9f*d,p);
            } else {
                p.setColor(0xff28426b);
                c.drawCircle(0,0,4.6f*d,p);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(0xb2def8ff);
                p.setStrokeWidth(1.2f*d);
                c.drawCircle(0,0,4.2f*d,p);
                p.setStyle(Paint.Style.FILL);
            }
            c.restore();
        }
    }
}
