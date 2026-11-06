package io.github.kurdojotaro.picadoosh.feature.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import java.io.File
import java.io.FileOutputStream

internal class SyntheticBenchmarkSceneRenderer {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun render(sceneId: String, output: File) {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(245, 245, 240))
        when (sceneId) {
            "S01" -> circle(canvas, Color.RED, 256f, 256f, 150f)
            "S02" -> rectangle(canvas, Color.BLUE, 110f, 110f, 402f, 402f)
            "S03" -> triangle(canvas, Color.rgb(20, 150, 60), 256f, 80f, 90f, 420f, 422f, 420f)
            "S04" -> vehicleScene(canvas, Color.RED, bus = false)
            "S05" -> vehicleScene(canvas, Color.BLUE, bus = false)
            "S06" -> vehicleScene(canvas, Color.YELLOW, bus = true)
            "S07" -> bicycleScene(canvas)
            "S08" -> animalScene(canvas, cat = true, dog = false)
            "S09" -> animalScene(canvas, cat = false, dog = true)
            "S10" -> animalScene(canvas, cat = true, dog = true)
            "S11" -> mountainLake(canvas)
            "S12" -> beachSunset(canvas)
            "S13" -> forestPath(canvas)
            "S14" -> snowyMountain(canvas)
            "S15" -> cityStreet(canvas, night = false)
            "S16" -> villageHouse(canvas)
            "S17" -> classroomBoard(canvas)
            "S18" -> notebook(canvas)
            "S19" -> computer(canvas)
            "S20" -> phone(canvas)
            "S21" -> coffee(canvas)
            "S22" -> fruitBowl(canvas)
            "S23" -> pizza(canvas)
            "S24" -> cake(canvas)
            "S25" -> people(canvas, 1)
            "S26" -> people(canvas, 2)
            "S27" -> people(canvas, 3)
            "S28" -> personLeftOfTree(canvas)
            "S29" -> dogUnderTable(canvas)
            "S30" -> ballAndBox(canvas, ballOnTop = true)
            "S31" -> ballAndBox(canvas, ballOnTop = false)
            "S32" -> flowerGarden(canvas)
            "S33" -> bridge(canvas)
            "S34" -> airplane(canvas)
            "S35" -> boat(canvas)
            "S36" -> cityStreet(canvas, night = true)
            else -> error("Unknown synthetic scene: $sceneId")
        }
        output.parentFile?.mkdirs()
        FileOutputStream(output).use { stream ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, stream))
            stream.fd.sync()
        }
        bitmap.recycle()
    }

    private fun vehicleScene(canvas: Canvas, color: Int, bus: Boolean) {
        skyAndGround(canvas)
        paint.color = Color.DKGRAY
        canvas.drawRect(0f, 330f, 512f, 512f, paint)
        val body = if (bus) RectF(80f, 205f, 440f, 365f) else RectF(105f, 270f, 410f, 380f)
        paint.color = color
        canvas.drawRoundRect(body, 24f, 24f, paint)
        if (!bus) {
            canvas.drawRect(180f, 220f, 330f, 290f, paint)
        }
        paint.color = Color.rgb(80, 120, 150)
        val windowCount = if (bus) 4 else 2
        repeat(windowCount) { index ->
            val left = if (bus) 105f + index * 75f else 190f + index * 75f
            canvas.drawRect(left, if (bus) 230f else 235f, left + 55f, if (bus) 290f else 285f, paint)
        }
        wheel(canvas, 155f, 385f)
        wheel(canvas, 365f, 385f)
    }

    private fun bicycleScene(canvas: Canvas) {
        skyAndGround(canvas)
        tree(canvas, 400f, 280f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 12f
        paint.color = Color.BLACK
        canvas.drawCircle(145f, 370f, 70f, paint)
        canvas.drawCircle(340f, 370f, 70f, paint)
        canvas.drawLine(145f, 370f, 230f, 270f, paint)
        canvas.drawLine(230f, 270f, 290f, 370f, paint)
        canvas.drawLine(145f, 370f, 290f, 370f, paint)
        canvas.drawLine(230f, 270f, 340f, 370f, paint)
        canvas.drawLine(230f, 270f, 330f, 245f, paint)
        paint.style = Paint.Style.FILL
    }

    private fun animalScene(canvas: Canvas, cat: Boolean, dog: Boolean) {
        canvas.drawColor(Color.rgb(222, 235, 202))
        if (cat) cat(canvas, if (dog) 165f else 256f, 300f)
        if (dog) dog(canvas, if (cat) 350f else 256f, 315f)
    }

    private fun mountainLake(canvas: Canvas) {
        canvas.drawColor(Color.rgb(155, 210, 245))
        triangle(canvas, Color.GRAY, 60f, 310f, 225f, 70f, 360f, 310f)
        triangle(canvas, Color.DKGRAY, 190f, 310f, 355f, 95f, 500f, 310f)
        rectangle(canvas, Color.rgb(40, 130, 210), 0f, 310f, 512f, 512f)
        rectangle(canvas, Color.rgb(45, 150, 70), 0f, 275f, 512f, 315f)
    }

    private fun beachSunset(canvas: Canvas) {
        canvas.drawColor(Color.rgb(244, 145, 90))
        circle(canvas, Color.YELLOW, 370f, 170f, 70f)
        rectangle(canvas, Color.rgb(40, 120, 190), 0f, 265f, 512f, 405f)
        rectangle(canvas, Color.rgb(230, 200, 130), 0f, 405f, 512f, 512f)
    }

    private fun forestPath(canvas: Canvas) {
        canvas.drawColor(Color.rgb(88, 145, 70))
        repeat(7) { index -> tree(canvas, 45f + index * 75f, 275f) }
        val path = Path().apply {
            moveTo(225f, 250f)
            lineTo(285f, 250f)
            lineTo(420f, 512f)
            lineTo(80f, 512f)
            close()
        }
        paint.color = Color.rgb(150, 105, 65)
        canvas.drawPath(path, paint)
    }

    private fun snowyMountain(canvas: Canvas) {
        canvas.drawColor(Color.rgb(180, 220, 250))
        triangle(canvas, Color.rgb(110, 120, 135), 35f, 455f, 260f, 65f, 490f, 455f)
        triangle(canvas, Color.WHITE, 165f, 230f, 260f, 65f, 355f, 230f)
    }

    private fun cityStreet(canvas: Canvas, night: Boolean) {
        canvas.drawColor(if (night) Color.rgb(18, 24, 55) else Color.rgb(160, 210, 245))
        if (night) circle(canvas, Color.rgb(245, 240, 180), 420f, 70f, 35f)
        val colors = intArrayOf(Color.DKGRAY, Color.GRAY, Color.rgb(80, 85, 95), Color.rgb(65, 75, 90))
        repeat(4) { index ->
            val left = index * 128f
            val top = 130f + (index % 2) * 65f
            rectangle(canvas, colors[index], left, top, left + 110f, 430f)
            repeat(3) { row -> repeat(2) { column ->
                rectangle(canvas, if (night) Color.YELLOW else Color.rgb(120, 185, 225), left + 20 + column * 45, top + 30 + row * 65, left + 50 + column * 45, top + 60 + row * 65)
            } }
        }
        rectangle(canvas, Color.DKGRAY, 0f, 430f, 512f, 512f)
    }

    private fun villageHouse(canvas: Canvas) {
        skyAndGround(canvas)
        rectangle(canvas, Color.rgb(235, 220, 180), 120f, 245f, 365f, 430f)
        triangle(canvas, Color.rgb(170, 45, 35), 90f, 250f, 242f, 125f, 395f, 250f)
        rectangle(canvas, Color.rgb(100, 60, 35), 220f, 330f, 280f, 430f)
        tree(canvas, 430f, 285f)
    }

    private fun classroomBoard(canvas: Canvas) {
        canvas.drawColor(Color.rgb(220, 205, 175))
        rectangle(canvas, Color.rgb(30, 80, 55), 45f, 65f, 467f, 365f)
        paint.color = Color.WHITE
        paint.textSize = 72f
        paint.strokeWidth = 5f
        canvas.drawText("∫ x² dx", 130f, 220f, paint)
        rectangle(canvas, Color.rgb(140, 85, 50), 0f, 410f, 512f, 512f)
    }

    private fun notebook(canvas: Canvas) {
        canvas.drawColor(Color.rgb(160, 110, 70))
        rectangle(canvas, Color.WHITE, 70f, 45f, 442f, 470f)
        paint.color = Color.rgb(170, 205, 235)
        paint.strokeWidth = 3f
        repeat(9) { row -> canvas.drawLine(90f, 110f + row * 38f, 420f, 110f + row * 38f, paint) }
        paint.color = Color.DKGRAY
        paint.strokeWidth = 8f
        repeat(7) { row ->
            val y = 125f + row * 45f
            canvas.drawLine(115f, y, 220f + (row % 3) * 55f, y + 8f, paint)
        }
    }

    private fun computer(canvas: Canvas) {
        canvas.drawColor(Color.rgb(190, 155, 115))
        rectangle(canvas, Color.DKGRAY, 80f, 70f, 432f, 335f)
        rectangle(canvas, Color.rgb(80, 150, 220), 100f, 90f, 412f, 315f)
        rectangle(canvas, Color.DKGRAY, 235f, 335f, 275f, 405f)
        rectangle(canvas, Color.GRAY, 165f, 405f, 345f, 430f)
    }

    private fun phone(canvas: Canvas) {
        canvas.drawColor(Color.rgb(225, 225, 225))
        paint.color = Color.BLACK
        canvas.drawRoundRect(RectF(155f, 35f, 357f, 477f), 30f, 30f, paint)
        rectangle(canvas, Color.rgb(235, 240, 250), 172f, 80f, 340f, 430f)
        val colors = intArrayOf(Color.RED, Color.BLUE, Color.GREEN, Color.YELLOW, Color.MAGENTA, Color.CYAN)
        repeat(6) { index ->
            paint.color = colors[index]
            val column = index % 2
            val row = index / 2
            canvas.drawRoundRect(RectF(190f + column * 75f, 115f + row * 90f, 245f + column * 75f, 170f + row * 90f), 12f, 12f, paint)
        }
    }

    private fun coffee(canvas: Canvas) {
        rectangle(canvas, Color.rgb(145, 95, 55), 0f, 285f, 512f, 512f)
        paint.color = Color.WHITE
        canvas.drawOval(RectF(150f, 170f, 350f, 370f), paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 25f
        canvas.drawCircle(350f, 275f, 58f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(80, 45, 25)
        canvas.drawOval(RectF(175f, 185f, 325f, 335f), paint)
    }

    private fun fruitBowl(canvas: Canvas) {
        canvas.drawColor(Color.rgb(230, 220, 195))
        paint.color = Color.rgb(90, 125, 190)
        canvas.drawArc(RectF(95f, 220f, 417f, 480f), 0f, 180f, true, paint)
        circle(canvas, Color.RED, 180f, 235f, 60f)
        circle(canvas, Color.rgb(255, 145, 30), 275f, 210f, 62f)
        paint.color = Color.YELLOW
        canvas.drawOval(RectF(265f, 155f, 420f, 255f), paint)
    }

    private fun pizza(canvas: Canvas) {
        canvas.drawColor(Color.rgb(220, 205, 180))
        circle(canvas, Color.WHITE, 256f, 270f, 205f)
        circle(canvas, Color.rgb(230, 180, 70), 256f, 270f, 165f)
        repeat(7) { index ->
            val angle = index * (Math.PI * 2 / 7)
            circle(canvas, Color.rgb(180, 50, 45), (256 + kotlin.math.cos(angle) * 95).toFloat(), (270 + kotlin.math.sin(angle) * 95).toFloat(), 22f)
        }
    }

    private fun cake(canvas: Canvas) {
        canvas.drawColor(Color.rgb(235, 225, 210))
        rectangle(canvas, Color.rgb(235, 130, 155), 105f, 255f, 407f, 430f)
        repeat(3) { index ->
            rectangle(canvas, Color.rgb(80, 140, 220), 175f + index * 80f, 155f, 190f + index * 80f, 255f)
            triangle(canvas, Color.YELLOW, 165f + index * 80f, 155f, 182f + index * 80f, 115f, 200f + index * 80f, 155f)
        }
    }

    private fun people(canvas: Canvas, count: Int) {
        canvas.drawColor(Color.rgb(210, 225, 240))
        val positions = when (count) {
            1 -> floatArrayOf(256f)
            2 -> floatArrayOf(175f, 337f)
            else -> floatArrayOf(115f, 256f, 397f)
        }
        positions.forEachIndexed { index, x -> person(canvas, x, 250f, intArrayOf(Color.RED, Color.BLUE, Color.GREEN)[index]) }
    }

    private fun personLeftOfTree(canvas: Canvas) {
        skyAndGround(canvas)
        person(canvas, 150f, 270f, Color.BLUE)
        tree(canvas, 375f, 270f)
    }

    private fun dogUnderTable(canvas: Canvas) {
        canvas.drawColor(Color.rgb(235, 225, 205))
        rectangle(canvas, Color.rgb(125, 80, 45), 70f, 150f, 442f, 210f)
        rectangle(canvas, Color.rgb(125, 80, 45), 95f, 210f, 130f, 455f)
        rectangle(canvas, Color.rgb(125, 80, 45), 382f, 210f, 417f, 455f)
        dog(canvas, 255f, 345f)
    }

    private fun ballAndBox(canvas: Canvas, ballOnTop: Boolean) {
        canvas.drawColor(Color.rgb(235, 235, 225))
        if (ballOnTop) {
            rectangle(canvas, Color.BLUE, 150f, 275f, 365f, 455f)
            circle(canvas, Color.RED, 257f, 185f, 85f)
        } else {
            rectangle(canvas, Color.RED, 150f, 75f, 365f, 255f)
            circle(canvas, Color.BLUE, 257f, 365f, 85f)
        }
    }

    private fun flowerGarden(canvas: Canvas) {
        canvas.drawColor(Color.rgb(130, 195, 100))
        val colors = intArrayOf(Color.RED, Color.YELLOW, Color.MAGENTA)
        repeat(9) { index ->
            val x = 70f + (index % 3) * 185f
            val y = 130f + (index / 3) * 145f
            paint.color = Color.rgb(40, 120, 45)
            canvas.drawRect(x - 5f, y, x + 5f, y + 85f, paint)
            repeat(6) { petal ->
                val angle = petal * Math.PI / 3
                circle(canvas, colors[index % colors.size], x + (kotlin.math.cos(angle) * 25).toFloat(), y + (kotlin.math.sin(angle) * 25).toFloat(), 18f)
            }
            circle(canvas, Color.rgb(110, 70, 25), x, y, 14f)
        }
    }

    private fun bridge(canvas: Canvas) {
        canvas.drawColor(Color.rgb(170, 215, 245))
        rectangle(canvas, Color.rgb(40, 135, 205), 0f, 280f, 512f, 512f)
        paint.color = Color.GRAY
        canvas.drawArc(RectF(45f, 170f, 467f, 440f), 180f, 180f, false, stroke(55f))
        paint.style = Paint.Style.FILL
        rectangle(canvas, Color.DKGRAY, 30f, 205f, 482f, 260f)
    }

    private fun airplane(canvas: Canvas) {
        canvas.drawColor(Color.rgb(130, 195, 245))
        repeat(3) { index ->
            paint.color = Color.WHITE
            canvas.drawOval(RectF(45f + index * 160f, 85f + (index % 2) * 80f, 185f + index * 160f, 155f + (index % 2) * 80f), paint)
        }
        paint.color = Color.WHITE
        val plane = Path().apply {
            moveTo(70f, 300f); lineTo(410f, 250f); lineTo(470f, 285f); lineTo(330f, 325f)
            lineTo(260f, 420f); lineTo(210f, 425f); lineTo(230f, 335f); lineTo(95f, 355f); close()
        }
        canvas.drawPath(plane, paint)
    }

    private fun boat(canvas: Canvas) {
        canvas.drawColor(Color.rgb(145, 205, 245))
        rectangle(canvas, Color.rgb(35, 125, 200), 0f, 285f, 512f, 512f)
        paint.color = Color.WHITE
        val hull = Path().apply {
            moveTo(95f, 270f); lineTo(420f, 270f); lineTo(350f, 375f); lineTo(165f, 375f); close()
        }
        canvas.drawPath(hull, paint)
        rectangle(canvas, Color.DKGRAY, 250f, 100f, 265f, 270f)
        triangle(canvas, Color.WHITE, 265f, 115f, 265f, 245f, 390f, 245f)
    }

    private fun skyAndGround(canvas: Canvas) {
        canvas.drawColor(Color.rgb(155, 210, 245))
        rectangle(canvas, Color.rgb(75, 160, 80), 0f, 320f, 512f, 512f)
    }

    private fun tree(canvas: Canvas, x: Float, y: Float) {
        rectangle(canvas, Color.rgb(100, 65, 35), x - 18f, y, x + 18f, y + 155f)
        circle(canvas, Color.rgb(35, 135, 55), x, y - 25f, 82f)
    }

    private fun person(canvas: Canvas, x: Float, y: Float, color: Int) {
        circle(canvas, Color.rgb(225, 180, 145), x, y - 95f, 42f)
        rectangle(canvas, color, x - 48f, y - 45f, x + 48f, y + 120f)
        rectangle(canvas, Color.DKGRAY, x - 42f, y + 120f, x - 8f, y + 230f)
        rectangle(canvas, Color.DKGRAY, x + 8f, y + 120f, x + 42f, y + 230f)
    }

    private fun cat(canvas: Canvas, x: Float, y: Float) {
        paint.color = Color.BLACK
        canvas.drawOval(RectF(x - 70f, y - 30f, x + 70f, y + 100f), paint)
        circle(canvas, Color.BLACK, x, y - 80f, 62f)
        triangle(canvas, Color.BLACK, x - 60f, y - 105f, x - 35f, y - 165f, x - 5f, y - 110f)
        triangle(canvas, Color.BLACK, x + 5f, y - 110f, x + 35f, y - 165f, x + 60f, y - 105f)
    }

    private fun dog(canvas: Canvas, x: Float, y: Float) {
        paint.color = Color.WHITE
        canvas.drawOval(RectF(x - 78f, y - 20f, x + 78f, y + 105f), paint)
        circle(canvas, Color.WHITE, x, y - 78f, 66f)
        paint.color = Color.rgb(125, 85, 50)
        canvas.drawOval(RectF(x - 75f, y - 125f, x - 35f, y - 30f), paint)
        canvas.drawOval(RectF(x + 35f, y - 125f, x + 75f, y - 30f), paint)
    }

    private fun wheel(canvas: Canvas, x: Float, y: Float) {
        circle(canvas, Color.BLACK, x, y, 42f)
        circle(canvas, Color.LTGRAY, x, y, 19f)
    }

    private fun circle(canvas: Canvas, color: Int, x: Float, y: Float, radius: Float) {
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawCircle(x, y, radius, paint)
    }

    private fun rectangle(canvas: Canvas, color: Int, left: Float, top: Float, right: Float, bottom: Float) {
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawRect(left, top, right, bottom, paint)
    }

    private fun triangle(canvas: Canvas, color: Int, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawPath(Path().apply {
            moveTo(x1, y1); lineTo(x2, y2); lineTo(x3, y3); close()
        }, paint)
    }

    private fun stroke(width: Float): Paint = Paint(paint).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
    }

    private companion object {
        const val SIZE = 512
    }
}
