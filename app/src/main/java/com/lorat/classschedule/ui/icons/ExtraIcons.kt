package com.lorat.classschedule.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val W = 0.075f

private fun DrawScope.seg(color: Color, x1: Float, y1: Float, x2: Float, y2: Float) {
    drawLine(color, Offset(x1 * size.width, y1 * size.height), Offset(x2 * size.width, y2 * size.height), strokeWidth = size.minDimension * W, cap = StrokeCap.Round)
}

private fun DrawScope.outline(color: Color, l: Float, t: Float, r: Float, b: Float, radius: Float = 0.12f) {
    drawRoundRect(
        color = color,
        topLeft = Offset(l * size.width, t * size.height),
        size = Size((r - l) * size.width, (b - t) * size.height),
        cornerRadius = CornerRadius(radius * size.minDimension, radius * size.minDimension),
        style = Stroke(width = size.minDimension * W),
    )
}

/** 学校：屋顶 + 楼体 + 门。 */
@Composable
fun SchoolIcon(tint: Color, iconSize: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(iconSize)) {
        seg(tint, 0.12f, 0.42f, 0.5f, 0.16f)
        seg(tint, 0.5f, 0.16f, 0.88f, 0.42f)
        seg(tint, 0.24f, 0.42f, 0.24f, 0.84f)
        seg(tint, 0.76f, 0.42f, 0.76f, 0.84f)
        seg(tint, 0.1f, 0.84f, 0.9f, 0.84f)
        seg(tint, 0.5f, 0.16f, 0.5f, 0.08f)
        seg(tint, 0.5f, 0.08f, 0.62f, 0.13f)
        seg(tint, 0.5f, 0.08f, 0.38f, 0.13f)
        outline(tint, 0.42f, 0.56f, 0.58f, 0.84f, 0.04f)
    }
}

/** 图片：圆角框 + 太阳 + 山。 */
@Composable
fun ImageIcon(tint: Color, iconSize: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(iconSize)) {
        outline(tint, 0.14f, 0.2f, 0.86f, 0.8f, 0.14f)
        val r = size.minDimension * 0.08f
        drawCircle(tint, r, Offset(size.width * 0.34f, size.height * 0.38f))
        seg(tint, 0.2f, 0.72f, 0.42f, 0.52f)
        seg(tint, 0.42f, 0.52f, 0.58f, 0.66f)
        seg(tint, 0.58f, 0.66f, 0.7f, 0.54f)
        seg(tint, 0.7f, 0.54f, 0.84f, 0.68f)
    }
}

/** 文件：折角 + 文字线。 */
@Composable
fun FileIcon(tint: Color, iconSize: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(iconSize)) {
        seg(tint, 0.26f, 0.12f, 0.6f, 0.12f)
        seg(tint, 0.6f, 0.12f, 0.78f, 0.3f)
        seg(tint, 0.78f, 0.3f, 0.78f, 0.88f)
        seg(tint, 0.78f, 0.88f, 0.26f, 0.88f)
        seg(tint, 0.26f, 0.88f, 0.26f, 0.12f)
        seg(tint, 0.6f, 0.12f, 0.6f, 0.3f)
        seg(tint, 0.6f, 0.3f, 0.78f, 0.3f)
        seg(tint, 0.38f, 0.48f, 0.66f, 0.48f)
        seg(tint, 0.38f, 0.62f, 0.66f, 0.62f)
        seg(tint, 0.38f, 0.76f, 0.56f, 0.76f)
    }
}

/** 备份：环形箭头。 */
@Composable
fun BackupIcon(tint: Color, iconSize: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(iconSize)) {
        val stroke = size.minDimension * W
        drawArc(
            color = tint,
            startAngle = -60f,
            sweepAngle = 280f,
            useCenter = false,
            topLeft = Offset(0.2f * size.width, 0.2f * size.height),
            size = Size(0.6f * size.width, 0.6f * size.height),
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        seg(tint, 0.68f, 0.1f, 0.68f, 0.28f)
        seg(tint, 0.68f, 0.1f, 0.52f, 0.16f)
        seg(tint, 0.68f, 0.1f, 0.82f, 0.18f)
    }
}

/** 粘贴：剪贴板。 */
@Composable
fun ClipboardIcon(tint: Color, iconSize: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(iconSize)) {
        outline(tint, 0.22f, 0.2f, 0.78f, 0.88f, 0.12f)
        outline(tint, 0.36f, 0.1f, 0.64f, 0.28f, 0.08f)
        seg(tint, 0.38f, 0.46f, 0.62f, 0.46f)
        seg(tint, 0.38f, 0.6f, 0.62f, 0.6f)
        seg(tint, 0.38f, 0.74f, 0.54f, 0.74f)
    }
}

/** 课表管理：四宫格。 */
@Composable
fun GridIcon(tint: Color, iconSize: Dp = 20.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(iconSize)) {
        outline(tint, 0.16f, 0.16f, 0.46f, 0.46f, 0.1f)
        outline(tint, 0.54f, 0.16f, 0.84f, 0.46f, 0.1f)
        outline(tint, 0.16f, 0.54f, 0.46f, 0.84f, 0.1f)
        outline(tint, 0.54f, 0.54f, 0.84f, 0.84f, 0.1f)
    }
}

/** 加号。 */
@Composable
fun PlusIcon(tint: Color, iconSize: Dp = 18.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(iconSize)) {
        seg(tint, 0.5f, 0.2f, 0.5f, 0.8f)
        seg(tint, 0.2f, 0.5f, 0.8f, 0.5f)
    }
}
