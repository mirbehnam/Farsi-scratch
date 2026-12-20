package ir.behnamapps.fascratch.inappbilling.learning

/** Keeps the last accepted location across taps; movement anchors are separate per finger. */
internal class CodingTouchActivity(private val radiusPx: Float) {
    init { require(radiusPx.isFinite() && radiusPx > 0) }
    private class Point(var x: Float, var y: Float)
    private val pointers = mutableMapOf<Int, Point>()
    private var accepted: Point? = null
    private val distanceSquared = radiusPx * radiusPx

    fun down(pointer: Int, x: Float, y: Float): Boolean {
        if (!x.isFinite() || !y.isFinite()) return false
        pointers[pointer] = Point(x, y)
        val last = accepted
        return if (last == null || moved(last, x, y)) { accept(x, y); true } else false
    }

    fun move(pointer: Int, x: Float, y: Float): Boolean {
        if (!x.isFinite() || !y.isFinite()) return false
        val anchor = pointers[pointer] ?: return false
        if (!moved(anchor, x, y)) return false
        anchor.x = x; anchor.y = y
        accept(x, y)
        return true
    }

    fun up(pointer: Int) { pointers.remove(pointer) }
    fun cancel() { pointers.clear() } // Keep the accepted point: cancel/restart is not new activity.

    private fun moved(point: Point, x: Float, y: Float): Boolean {
        val dx = x - point.x; val dy = y - point.y
        return dx * dx + dy * dy >= distanceSquared
    }

    private fun accept(x: Float, y: Float) {
        val point = accepted
        if (point == null) accepted = Point(x, y) else { point.x = x; point.y = y }
    }

    companion object { const val RADIUS_DP = 24f }
}
