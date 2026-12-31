package com.ahmet.canlitv.model

object Qualities {
    /**
     * Kalite düğmesine her basışta sıradaki seçenek: Otomatik (null), en yüksek, ... en düşük, Otomatik.
     * Tek seçenek varsa hep Otomatik.
     */
    fun next(current: Int?, heights: List<Int>): Int? {
        val ordered = heights.distinct().sortedDescending()
        if (ordered.size < 2) return null
        return if (current == null) ordered.first() else ordered.firstOrNull { it < current }
    }
}
