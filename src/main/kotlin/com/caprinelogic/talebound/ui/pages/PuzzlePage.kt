package com.caprinelogic.talebound.ui.pages

import com.caprinelogic.talebound.model.Search
import com.caprinelogic.talebound.model.SearchLimit
import com.caprinelogic.talebound.ui.board.BoardCanvas
import com.caprinelogic.talebound.ui.board.Edit
import com.caprinelogic.talebound.ui.board.Scene
import com.caprinelogic.talebound.ui.controls.*
import org.eclipse.swt.SWT
import org.eclipse.swt.SWTException
import org.eclipse.swt.accessibility.AccessibleAdapter
import org.eclipse.swt.accessibility.AccessibleEvent
import org.eclipse.swt.custom.ScrolledComposite
import org.eclipse.swt.layout.GridData
import org.eclipse.swt.layout.GridLayout
import org.eclipse.swt.widgets.*
import kotlin.concurrent.thread

internal data class Replay(
    internal val steps: Int,
    internal val initial: Int,
    internal val caption: (Int) -> String,
    internal val scene: (Int) -> Scene
)

internal class PuzzlePage(folder: TabFolder, name: String) {
    private val root = Composite(folder, SWT.NONE)
    internal val tools: Composite
    internal val board: BoardCanvas
    private val status: Label
    private val solve: Button
    private val back: Button
    private val next: Button
    private val input: Button
    private val scrubber: Scale

    private var replay: Replay? = null
    private var position = 0
    private var worker: Thread? = null
    private var generation = 0
    private var seconds: Int = 30

    internal var onSolve: () -> Unit = {}
    internal var onEdit: (Int, Edit) -> Unit = { _, _ -> }
    internal var onBrushKey: (Int) -> Boolean = { false }
    internal lateinit var startingScene: () -> Scene

    init {
        TabItem(folder, SWT.NONE).apply {
            text = name
            control = root
        }

        root.layout = GridLayout(2, false).apply {
            marginWidth = 16
            marginHeight = 14
            horizontalSpacing = 16
            verticalSpacing = 10
        }

        tools = createToolsPanel()

        board = BoardCanvas(root) { showStep(position + 1) }
        board.control.layoutData = fill(vertical = true)
        board.edit = { cell, action -> onEdit(cell, action) }
        board.brushKey = { key -> onBrushKey(key) }
        board.replayKey = ::handleReplayKey

        val commands = root.line(2)
        commands.layoutData = GridData(SWT.FILL, SWT.CENTER, false, false)

        solve = commands.button("Solve") {
            if (worker != null) {
                reset("Search cancelled.")
            } else {
                onSolve()
            }
        }.apply { layoutData = fill() }

        input = commands.button("Back to input") { reset() }

        val navigation = root.line(3)
        status = Label(navigation, SWT.WRAP).apply {
            layoutData = fill().apply {
                horizontalSpan = 3
                widthHint = 160
            }
        }
        back = navigation.button("◀  Previous") { showStep(position - 1) }
        scrubber = Scale(navigation, SWT.HORIZONTAL).apply {
            layoutData = fill()
            toolTipText = "Jump to a solution step"
            accessible.addAccessibleListener(object : AccessibleAdapter() {
                override fun getName(event: AccessibleEvent) {
                    event.result = "Solution step"
                }
            })
            addListener(SWT.Selection) { showStep(selection) }
        }
        next = navigation.button("Next  ▶") { showStep(position + 1) }

        root.addDisposeListener {
            generation++
            worker?.interrupt()
        }
    }

    private fun createToolsPanel(): Composite {
        val scroll = ScrolledComposite(root, SWT.V_SCROLL)
        scroll.layoutData = GridData(SWT.FILL, SWT.FILL, false, true).apply { widthHint = 234 }
        scroll.expandHorizontal = true
        scroll.expandVertical = true

        val tools = Composite(scroll, SWT.NONE)
        tools.layout = GridLayout(1, false).apply {
            marginWidth = 1
            marginHeight = 4
            verticalSpacing = 8
        }
        scroll.content = tools
        scroll.addListener(SWT.Resize) {
            scroll.updateContentHeight(tools)
        }

        return tools
    }

    private fun handleReplayKey(key: Int): Boolean {
        val result = replay ?: return false
        val step = when (key) {
            SWT.ARROW_LEFT -> position - 1
            SWT.ARROW_RIGHT -> position + 1
            SWT.HOME -> 0
            SWT.END -> result.steps
            else -> return false
        }

        showStep(step)

        return true
    }

    internal fun searchLimit() {
        val time = tools.line(2)
        time.label("Search limit (seconds)")
        time.number(seconds, 1, 120) { seconds = it }
    }

    internal fun hint(text: String) {
        Label(tools, SWT.WRAP).apply {
            this.text = text
            layoutData = fill().apply { widthHint = 210 }
        }
    }

    internal fun reset(message: String = "Ready to solve.") {
        generation++
        worker?.interrupt()
        worker = null
        replay = null

        setInputEnabled(true)
        board.scene = startingScene()

        solve.text = "Solve"
        solve.isEnabled = true
        input.isEnabled = false
        back.isEnabled = false
        next.isEnabled = false

        scrubber.isEnabled = false
        scrubber.selection = 0
        status.text = message
        root.layout(true, true)
    }

    private fun showStep(index: Int) {
        val result = replay ?: return
        position = index.coerceIn(0, result.steps)
        board.scene = result.scene(position)

        val note = result.caption(position)
        status.text = if (result.steps == 0) note else "$position / ${result.steps}    $note"

        back.isEnabled = position > 0
        next.isEnabled = position < result.steps
        scrubber.maximum = maxOf(1, result.steps)
        scrubber.pageIncrement = maxOf(1, result.steps / 5)
        scrubber.selection = position
        scrubber.isEnabled = result.steps > 0
        status.requestLayout()
    }

    internal fun search(noSolution: String, compute: (Search) -> Replay?) {
        reset("Searching...")

        val ticket = generation
        val display = root.display
        val timeLimit = seconds
        solve.text = "Cancel"
        setInputEnabled(false)

        worker = thread(start = false, isDaemon = true, name = "Talebound solver") {
            var error = noSolution
            val result = try {
                compute(Search(timeLimit))
            } catch (_: InterruptedException) {
                return@thread
            } catch (e: SearchLimit) {
                error = e.message.orEmpty()
                null
            } catch (e: IllegalArgumentException) {
                error = e.message.orEmpty()
                null
            } catch (e: Exception) {
                e.printStackTrace()
                error = "Search failed (${e.javaClass.simpleName})."
                null
            }

            try {
                display.asyncExec {
                    if (root.isDisposed || ticket != generation) {
                        return@asyncExec
                    }
                    finishSearch(result, error)
                }
            } catch (e: SWTException) {
                if (e.code != SWT.ERROR_DEVICE_DISPOSED) {
                    throw e
                }
            }
        }
        worker?.start()
    }

    private fun finishSearch(result: Replay?, error: String) {
        worker = null

        if (result == null) {
            reset(error)
            return
        }

        showReplay(result)
    }

    private fun setInputEnabled(enabled: Boolean) {
        tools.setInputsEnabled(enabled)
        board.editable = enabled
    }

    internal fun showReplay(result: Replay) {
        setInputEnabled(false)
        replay = result
        solve.text = "Solve"
        solve.isEnabled = false
        input.isEnabled = true

        showStep(result.initial)
    }
}
