package com.caprinelogic.talebound.ui.board

import com.caprinelogic.talebound.model.GemMove
import com.caprinelogic.talebound.model.Grid

internal enum class Edit { PLACE, RIGHT_CLICK, ROTATE, ERASE }

internal class Scene(
    internal val grid: Grid,
    internal val rows: List<String> = emptyList(),
    internal val ports: Boolean = false,
    internal val nextCell: Int? = null,
    internal val nextMove: GemMove? = null,
    internal val draw: Tile.(Int) -> Unit
)
