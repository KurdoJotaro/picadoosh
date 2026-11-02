package io.github.kurdojotaro.picadoosh.testtools.aibenchmark;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/** Original, deterministic synthetic scenes. It never reads MediaStore or user files. */
final class SyntheticSceneRenderer {
    private static final int SIZE = 512;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    void render(String sceneId, File output) throws IOException {
        Bitmap bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(Color.rgb(245, 245, 240));
            switch (sceneId) {
                case "S01" -> circle(canvas, Color.RED, 256, 256, 150);
                case "S02" -> rect(canvas, Color.BLUE, 110, 110, 402, 402);
                case "S03" -> triangle(canvas, Color.rgb(20, 150, 60), 256, 80, 90, 420, 422, 420);
                case "S04" -> vehicle(canvas, Color.RED, false);
                case "S05" -> vehicle(canvas, Color.BLUE, false);
                case "S06" -> vehicle(canvas, Color.YELLOW, true);
                case "S07" -> bicycle(canvas);
                case "S08" -> animals(canvas, true, false);
                case "S09" -> animals(canvas, false, true);
                case "S10" -> animals(canvas, true, true);
                case "S11" -> mountainLake(canvas);
                case "S12" -> beachSunset(canvas);
                case "S13" -> forestPath(canvas);
                case "S14" -> snowyMountain(canvas);
                case "S15" -> city(canvas, false);
                case "S16" -> villageHouse(canvas);
                case "S17" -> classroom(canvas);
                case "S18" -> notebook(canvas);
                case "S19" -> computer(canvas);
                case "S20" -> phone(canvas);
                case "S21" -> coffee(canvas);
                case "S22" -> fruitBowl(canvas);
                case "S23" -> pizza(canvas);
                case "S24" -> cake(canvas);
                case "S25" -> people(canvas, 1);
                case "S26" -> people(canvas, 2);
                case "S27" -> people(canvas, 3);
                case "S28" -> personLeftOfTree(canvas);
                case "S29" -> dogUnderTable(canvas);
                case "S30" -> ballAndBox(canvas, true);
                case "S31" -> ballAndBox(canvas, false);
                case "S32" -> flowerGarden(canvas);
                case "S33" -> bridge(canvas);
                case "S34" -> airplane(canvas);
                case "S35" -> boat(canvas);
                case "S36" -> city(canvas, true);
                default -> throw new IllegalArgumentException("Unknown synthetic scene: " + sceneId);
            }
            File parent = output.getParentFile();
            if (parent == null || (!parent.isDirectory() && !parent.mkdirs())) {
                throw new IOException("Cannot create synthetic output directory");
            }
            try (FileOutputStream stream = new FileOutputStream(output)) {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream)) {
                    throw new IOException("JPEG compression failed");
                }
                stream.getFD().sync();
            }
        } finally {
            bitmap.recycle();
        }
    }

    private void vehicle(Canvas c, int color, boolean bus) {
        skyGround(c);
        rect(c, Color.DKGRAY, 0, 330, 512, 512);
        rect(c, color, bus ? 70 : 105, bus ? 205 : 270, bus ? 445 : 410, bus ? 365 : 380);
        if (!bus) rect(c, color, 180, 220, 330, 290);
        int windows = bus ? 4 : 2;
        for (int i = 0; i < windows; i++) {
            float left = (bus ? 100 : 190) + i * 75;
            rect(c, Color.rgb(80, 120, 150), left, bus ? 230 : 235, left + 55, bus ? 290 : 285);
        }
        wheel(c, 155, 385);
        wheel(c, 365, 385);
    }

    private void bicycle(Canvas c) {
        skyGround(c);
        tree(c, 405, 270);
        stroke(c, Color.BLACK, 12, 145, 370, 230, 270);
        stroke(c, Color.BLACK, 12, 230, 270, 290, 370);
        stroke(c, Color.BLACK, 12, 145, 370, 290, 370);
        stroke(c, Color.BLACK, 12, 230, 270, 340, 370);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(12);
        paint.setColor(Color.BLACK);
        c.drawCircle(145, 370, 70, paint);
        c.drawCircle(340, 370, 70, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void animals(Canvas c, boolean cat, boolean dog) {
        c.drawColor(Color.rgb(222, 235, 202));
        if (cat) cat(c, dog ? 165 : 256, 300);
        if (dog) dog(c, cat ? 350 : 256, 315);
    }

    private void mountainLake(Canvas c) {
        c.drawColor(Color.rgb(155, 210, 245));
        triangle(c, Color.GRAY, 60, 310, 225, 70, 360, 310);
        triangle(c, Color.DKGRAY, 190, 310, 355, 95, 500, 310);
        rect(c, Color.rgb(45, 150, 70), 0, 275, 512, 315);
        rect(c, Color.rgb(40, 130, 210), 0, 315, 512, 512);
    }

    private void beachSunset(Canvas c) {
        c.drawColor(Color.rgb(244, 145, 90));
        circle(c, Color.YELLOW, 370, 170, 70);
        rect(c, Color.rgb(40, 120, 190), 0, 265, 512, 405);
        rect(c, Color.rgb(230, 200, 130), 0, 405, 512, 512);
    }

    private void forestPath(Canvas c) {
        c.drawColor(Color.rgb(88, 145, 70));
        for (int i = 0; i < 7; i++) tree(c, 35 + i * 75, 275);
        Path path = new Path();
        path.moveTo(225, 250); path.lineTo(285, 250); path.lineTo(420, 512);
        path.lineTo(80, 512); path.close();
        paint.setColor(Color.rgb(150, 105, 65));
        c.drawPath(path, paint);
    }

    private void snowyMountain(Canvas c) {
        c.drawColor(Color.rgb(180, 220, 250));
        triangle(c, Color.rgb(110, 120, 135), 35, 455, 260, 65, 490, 455);
        triangle(c, Color.WHITE, 165, 230, 260, 65, 355, 230);
    }

    private void city(Canvas c, boolean night) {
        c.drawColor(night ? Color.rgb(18, 24, 55) : Color.rgb(160, 210, 245));
        if (night) circle(c, Color.rgb(245, 240, 180), 420, 70, 35);
        int[] colors = {Color.DKGRAY, Color.GRAY, Color.rgb(80, 85, 95), Color.rgb(65, 75, 90)};
        for (int i = 0; i < 4; i++) {
            float left = i * 128;
            float top = 130 + (i % 2) * 65;
            rect(c, colors[i], left, top, left + 110, 430);
            for (int row = 0; row < 3; row++) for (int column = 0; column < 2; column++) {
                rect(c, night ? Color.YELLOW : Color.rgb(120, 185, 225),
                        left + 20 + column * 45, top + 30 + row * 65,
                        left + 50 + column * 45, top + 60 + row * 65);
            }
        }
        rect(c, Color.DKGRAY, 0, 430, 512, 512);
    }

    private void villageHouse(Canvas c) {
        skyGround(c);
        rect(c, Color.rgb(235, 220, 180), 120, 245, 365, 430);
        triangle(c, Color.rgb(170, 45, 35), 90, 250, 242, 125, 395, 250);
        rect(c, Color.rgb(100, 60, 35), 220, 330, 280, 430);
        tree(c, 430, 285);
    }

    private void classroom(Canvas c) {
        c.drawColor(Color.rgb(220, 205, 175));
        rect(c, Color.rgb(30, 80, 55), 45, 65, 467, 365);
        paint.setColor(Color.WHITE); paint.setTextSize(72);
        c.drawText("∫ x² dx", 130, 220, paint);
        rect(c, Color.rgb(140, 85, 50), 0, 410, 512, 512);
    }

    private void notebook(Canvas c) {
        c.drawColor(Color.rgb(160, 110, 70));
        rect(c, Color.WHITE, 70, 45, 442, 470);
        for (int i = 0; i < 9; i++) stroke(c, Color.rgb(170, 205, 235), 3, 90, 110 + i * 38, 420, 110 + i * 38);
        for (int i = 0; i < 7; i++) stroke(c, Color.DKGRAY, 8, 115, 125 + i * 45, 220 + (i % 3) * 55, 133 + i * 45);
    }

    private void computer(Canvas c) {
        c.drawColor(Color.rgb(190, 155, 115));
        rect(c, Color.DKGRAY, 80, 70, 432, 335);
        rect(c, Color.rgb(80, 150, 220), 100, 90, 412, 315);
        rect(c, Color.DKGRAY, 235, 335, 275, 405);
        rect(c, Color.GRAY, 165, 405, 345, 430);
    }

    private void phone(Canvas c) {
        c.drawColor(Color.rgb(225, 225, 225));
        paint.setColor(Color.BLACK); c.drawRoundRect(new RectF(155, 35, 357, 477), 30, 30, paint);
        rect(c, Color.rgb(235, 240, 250), 172, 80, 340, 430);
        int[] colors = {Color.RED, Color.BLUE, Color.GREEN, Color.YELLOW, Color.MAGENTA, Color.CYAN};
        for (int i = 0; i < colors.length; i++) {
            int col = i % 2, row = i / 2;
            paint.setColor(colors[i]);
            c.drawRoundRect(new RectF(190 + col * 75, 115 + row * 90, 245 + col * 75, 170 + row * 90), 12, 12, paint);
        }
    }

    private void coffee(Canvas c) {
        c.drawColor(Color.rgb(230, 220, 200));
        rect(c, Color.rgb(145, 95, 55), 0, 285, 512, 512);
        paint.setColor(Color.WHITE); c.drawOval(new RectF(150, 170, 350, 370), paint);
        paint.setColor(Color.rgb(80, 45, 25)); c.drawOval(new RectF(175, 185, 325, 335), paint);
    }

    private void fruitBowl(Canvas c) {
        c.drawColor(Color.rgb(230, 220, 195));
        paint.setColor(Color.rgb(90, 125, 190)); c.drawArc(new RectF(95, 220, 417, 480), 0, 180, true, paint);
        circle(c, Color.RED, 180, 235, 60); circle(c, Color.rgb(255, 145, 30), 275, 210, 62);
        paint.setColor(Color.YELLOW); c.drawOval(new RectF(265, 155, 420, 255), paint);
    }

    private void pizza(Canvas c) {
        c.drawColor(Color.rgb(220, 205, 180));
        circle(c, Color.WHITE, 256, 270, 205); circle(c, Color.rgb(230, 180, 70), 256, 270, 165);
        for (int i = 0; i < 7; i++) {
            double a = i * Math.PI * 2 / 7;
            circle(c, Color.rgb(180, 50, 45), (float) (256 + Math.cos(a) * 95), (float) (270 + Math.sin(a) * 95), 22);
        }
    }

    private void cake(Canvas c) {
        c.drawColor(Color.rgb(235, 225, 210));
        rect(c, Color.rgb(235, 130, 155), 105, 255, 407, 430);
        for (int i = 0; i < 3; i++) {
            rect(c, Color.rgb(80, 140, 220), 175 + i * 80, 155, 190 + i * 80, 255);
            triangle(c, Color.YELLOW, 165 + i * 80, 155, 182 + i * 80, 115, 200 + i * 80, 155);
        }
    }

    private void people(Canvas c, int count) {
        c.drawColor(Color.rgb(210, 225, 240));
        float[] xs = count == 1 ? new float[]{256} : count == 2 ? new float[]{175, 337} : new float[]{115, 256, 397};
        int[] colors = {Color.RED, Color.BLUE, Color.GREEN};
        for (int i = 0; i < xs.length; i++) person(c, xs[i], 250, colors[i]);
    }

    private void personLeftOfTree(Canvas c) { skyGround(c); person(c, 150, 270, Color.BLUE); tree(c, 375, 270); }

    private void dogUnderTable(Canvas c) {
        c.drawColor(Color.rgb(235, 225, 205));
        rect(c, Color.rgb(125, 80, 45), 70, 150, 442, 210);
        rect(c, Color.rgb(125, 80, 45), 95, 210, 130, 455);
        rect(c, Color.rgb(125, 80, 45), 382, 210, 417, 455);
        dog(c, 255, 345);
    }

    private void ballAndBox(Canvas c, boolean ballOnTop) {
        c.drawColor(Color.rgb(235, 235, 225));
        if (ballOnTop) { rect(c, Color.BLUE, 150, 275, 365, 455); circle(c, Color.RED, 257, 185, 85); }
        else { rect(c, Color.RED, 150, 75, 365, 255); circle(c, Color.BLUE, 257, 365, 85); }
    }

    private void flowerGarden(Canvas c) {
        c.drawColor(Color.rgb(130, 195, 100));
        int[] colors = {Color.RED, Color.YELLOW, Color.MAGENTA};
        for (int i = 0; i < 9; i++) {
            float x = 70 + (i % 3) * 185, y = 130 + (i / 3) * 145;
            rect(c, Color.rgb(40, 120, 45), x - 5, y, x + 5, y + 85);
            for (int p = 0; p < 6; p++) {
                double a = p * Math.PI / 3;
                circle(c, colors[i % 3], (float) (x + Math.cos(a) * 25), (float) (y + Math.sin(a) * 25), 18);
            }
            circle(c, Color.rgb(110, 70, 25), x, y, 14);
        }
    }

    private void bridge(Canvas c) {
        c.drawColor(Color.rgb(170, 215, 245)); rect(c, Color.rgb(40, 135, 205), 0, 280, 512, 512);
        paint.setColor(Color.GRAY); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(55); paint.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(new RectF(45, 170, 467, 440), 180, 180, false, paint); paint.setStyle(Paint.Style.FILL);
        rect(c, Color.DKGRAY, 30, 205, 482, 260);
    }

    private void airplane(Canvas c) {
        c.drawColor(Color.rgb(130, 195, 245)); paint.setColor(Color.WHITE);
        Path p = new Path(); p.moveTo(70, 300); p.lineTo(410, 250); p.lineTo(470, 285); p.lineTo(330, 325);
        p.lineTo(260, 420); p.lineTo(210, 425); p.lineTo(230, 335); p.lineTo(95, 355); p.close(); c.drawPath(p, paint);
    }

    private void boat(Canvas c) {
        c.drawColor(Color.rgb(145, 205, 245)); rect(c, Color.rgb(35, 125, 200), 0, 285, 512, 512);
        paint.setColor(Color.WHITE); Path p = new Path(); p.moveTo(95, 270); p.lineTo(420, 270); p.lineTo(350, 375); p.lineTo(165, 375); p.close(); c.drawPath(p, paint);
        rect(c, Color.DKGRAY, 250, 100, 265, 270); triangle(c, Color.WHITE, 265, 115, 265, 245, 390, 245);
    }

    private void skyGround(Canvas c) { c.drawColor(Color.rgb(155, 210, 245)); rect(c, Color.rgb(75, 160, 80), 0, 320, 512, 512); }
    private void tree(Canvas c, float x, float y) { rect(c, Color.rgb(100, 65, 35), x - 18, y, x + 18, y + 155); circle(c, Color.rgb(35, 135, 55), x, y - 25, 82); }
    private void person(Canvas c, float x, float y, int color) { circle(c, Color.rgb(225, 180, 145), x, y - 95, 42); rect(c, color, x - 48, y - 45, x + 48, y + 120); rect(c, Color.DKGRAY, x - 42, y + 120, x - 8, y + 230); rect(c, Color.DKGRAY, x + 8, y + 120, x + 42, y + 230); }
    private void cat(Canvas c, float x, float y) { paint.setColor(Color.BLACK); c.drawOval(new RectF(x - 70, y - 30, x + 70, y + 100), paint); circle(c, Color.BLACK, x, y - 80, 62); triangle(c, Color.BLACK, x - 60, y - 105, x - 35, y - 165, x - 5, y - 110); triangle(c, Color.BLACK, x + 5, y - 110, x + 35, y - 165, x + 60, y - 105); }
    private void dog(Canvas c, float x, float y) { paint.setColor(Color.WHITE); c.drawOval(new RectF(x - 78, y - 20, x + 78, y + 105), paint); circle(c, Color.WHITE, x, y - 78, 66); paint.setColor(Color.rgb(125, 85, 50)); c.drawOval(new RectF(x - 75, y - 125, x - 35, y - 30), paint); c.drawOval(new RectF(x + 35, y - 125, x + 75, y - 30), paint); }
    private void wheel(Canvas c, float x, float y) { circle(c, Color.BLACK, x, y, 42); circle(c, Color.LTGRAY, x, y, 19); }
    private void circle(Canvas c, int color, float x, float y, float radius) { paint.setStyle(Paint.Style.FILL); paint.setColor(color); c.drawCircle(x, y, radius, paint); }
    private void rect(Canvas c, int color, float left, float top, float right, float bottom) { paint.setStyle(Paint.Style.FILL); paint.setColor(color); c.drawRect(left, top, right, bottom, paint); }
    private void stroke(Canvas c, int color, float width, float x1, float y1, float x2, float y2) { paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(width); paint.setColor(color); c.drawLine(x1, y1, x2, y2, paint); paint.setStyle(Paint.Style.FILL); }
    private void triangle(Canvas c, int color, float x1, float y1, float x2, float y2, float x3, float y3) { paint.setStyle(Paint.Style.FILL); paint.setColor(color); Path p = new Path(); p.moveTo(x1, y1); p.lineTo(x2, y2); p.lineTo(x3, y3); p.close(); c.drawPath(p, paint); }
}
