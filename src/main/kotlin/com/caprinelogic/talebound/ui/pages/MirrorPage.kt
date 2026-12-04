package com.caprinelogic.talebound.ui.pages

import com.caprinelogic.talebound.model.BeamDirection
import com.caprinelogic.talebound.model.MirrorBeam
import com.caprinelogic.talebound.model.MirrorBoard
import com.caprinelogic.talebound.ui.board.*
import com.caprinelogic.talebound.ui.controls.choice
import com.caprinelogic.talebound.ui.controls.label
import org.eclipse.swt.widgets.TabFolder

private const val BEAM = 0xB54716
private const val MIRROR = 0x694881

private fun Tile.mirror(surface: Char) {
    val radius = size / 3
    val dx = if (surface == '|') 0 else radius
    val dy = when (surface) {
        '/' -> -radius
        '-' -> 0
        else -> radius
    }
    stroke(cx - dx, cy - dy, cx + dx, cy + dy, MIRROR, size / 7)
    stroke(cx - dx, cy - dy, cx + dx, cy + dy, 0xC8A8DD, size / 20)
}

private fun Tile.beam(edges: Int) {
    for (direction in BeamDirection.entries) {
        if (edges and direction.bit != 0) {
            val endX = x + (direction.dx + 1) * size / 2
            val endY = y + (direction.dy + 1) * size / 2
            stroke(cx, cy, endX, endY, BEAM, size / 14)
        }
    }
}

private fun Tile.arrow(direction: BeamDirection) {
    val tipX = cx + direction.dx * size * 2 / 5
    val tipY = cy + direction.dy * size * 2 / 5
    val wing = (size / 8).coerceAtLeast(2)
    val baseX = tipX - direction.dx * wing
    val baseY = tipY - direction.dy * wing
    stroke(baseX + direction.dy * wing, baseY - direction.dx * wing, tipX, tipY, BEAM, size / 16)
    stroke(baseX - direction.dy * wing, baseY + direction.dx * wing, tipX, tipY, BEAM, size / 16)
}

private fun mirrors(board: MirrorBoard, path: MirrorBeam, step: Int? = null): Scene {
    val next = step?.let { path.steps.getOrNull(it)?.cell }
    val stepsByCell = path.steps.associateBy { it.cell }
    return Scene(board.grid, nextCell = next) { cell ->
        val tile = board.tiles[cell]
        val guide = stepsByCell[cell]
        square(when {
            tile == '#' -> 0x514C5B
            cell == next -> GOLD
            else -> 0xF5F1F7
        })
        when (tile) {
            '|', '-', '/', '\\' -> mirror(if (step == null) tile else guide?.surface ?: tile)
        }

        beam(path.edges[cell])
        if (guide != null) {
            arrow(guide.outgoing)
        }
        if (tile == 'I' || tile == 'O') {
            disc(MIRROR, size * 4 / 5)
            label(if (tile == 'I') "IN" else "OUT", WHITE)
        }
    }
}

internal fun mirrorPage(folder: TabFolder) {
    val page = PuzzlePage(folder, "Darkhaven Mirrors")
    var board = MirrorBoard.variants.first()
    page.startingScene = { mirrors(board, board.startingBeam) }

    page.tools.label("Layout")
    page.tools.choice(MirrorBoard.variants.map { it.title }) {
        board = MirrorBoard.variants[it]
        page.reset()
    }
    page.hint("Select Solve to see the full route. At each gold mirror, rotate in 45° steps until the beam follows the arrow. Click the gold mirror to continue.")

    page.onSolve = {
        val layout = board
        val path = layout.solution
        page.showReplay(Replay(
            steps = path.steps.size,
            initial = 0,
            caption = { index ->
                val step = path.steps.getOrNull(index)
                if (step == null) {
                    "The beam reaches the outlet."
                } else {
                    val direction = step.outgoing.name.lowercase()
                    "Aim the beam $direction at ${layout.grid.name(step.cell)}."
                }
            },
            scene = { step -> mirrors(layout, path, step) },
        ))
    }
    page.reset()
}
