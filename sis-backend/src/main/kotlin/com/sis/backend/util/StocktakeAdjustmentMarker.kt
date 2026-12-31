package com.sis.backend.util

object StocktakeAdjustmentMarker {
    const val NOTE_PREFIX = "[AUTO_STOCKTAKE_ADJUSTMENT:"

    fun note(stocktakeId: Long): String = "$NOTE_PREFIX$stocktakeId]"
}
