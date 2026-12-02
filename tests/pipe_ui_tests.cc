#include "ui_test_support.h"
#include "puzzles/pipe/pipe_panel.h"
#include "ui/main_frame.h"

#include <memory>
#include <wx/choice.h>
#include <wx/notebook.h>
#include <wx/scrolwin.h>
#include <wx/stattext.h>

void testPipeUi()
{
    const auto frame = std::make_unique<MainFrame>();
    auto* tabs = find<wxNotebook>(frame.get(), "puzzle-tabs");
    require(tabs->GetPageCount() >= 4 && tabs->GetPageText(3) == "Pipe", "Pipe tab is missing.");
    tabs->SetSelection(3);
    auto* page = find<PipePanel>(tabs->GetCurrentPage(), "pipe-panel");
    auto* choice = find<wxChoice>(page, "pipe-variant");
    require(choice->GetCount() == 4 && choice->GetString(0) == "1" && choice->GetString(1) == "2"
        && choice->GetString(2) == "3" && choice->GetString(3) == "Custom", "Incorrect Pipe variants.");
    require(choice->GetSelection() == 0 && page->board().rows() == 5 && page->board().columns() == 5,
        "The Pipe tab should start on variant 1.");
    require(page->solution().has_value(), "The default variant has no solution.");
    const auto firstTurns = page->solution()->clockwiseTurns;

    auto* start = find<wxWindow>(page, "pipe-start");
    auto* solution = find<wxWindow>(page, "pipe-solution");
    require(start->IsShown() && solution->IsShown(), "Both Pipe boards should be visible.");
    require(start->GetScreenRect().GetRight() < solution->GetScreenRect().GetLeft(), "The Pipe boards overlap.");
    require(start->GetClientSize() == solution->GetClientSize(), "The Pipe boards should use the same scale.");
    require(start->GetClientSize().y >= start->FromDIP(325), "The Pipe board is clipped.");

    const auto select = [](wxChoice* control, const int index)
    {
        control->SetSelection(index);
        wxCommandEvent event(wxEVT_CHOICE, control->GetId());
        event.SetEventObject(control);
        event.SetInt(index);
        require(control->ProcessWindowEvent(event), "Pipe choice was not handled.");
    };
    select(choice, 1);
    require(page->board().rows() == 7 && page->board().columns() == 5 && page->solution(), "Missing variant 2.");
    select(choice, 2);
    require(page->board().rows() == 9 && page->board().columns() == 7, "The starting grid did not switch to variant 3.");
    const auto& third = page->solution();
    require(third && third->clockwiseTurns.size() == 9 && third->clockwiseTurns.back().size() == 7
        && third->clockwiseTurns.back()[3] == 3, "The solution grid did not switch to variant 3.");
    require(start->IsShown() && solution->IsShown() && start->GetClientSize() == solution->GetClientSize(),
        "Variant 3 boards are hidden or use different scales.");

    select(choice, 0);
    require(page->board().rows() == 5 && page->solution() && page->solution()->clockwiseTurns == firstTurns,
        "Switching back did not restore variant 1.");

    auto* editor = find<wxWindow>(page, "pipe-editor");
    require(!editor->IsShown(), "The built-in variants should be read-only.");
    select(choice, 3);
    auto* rows = find<wxChoice>(page, "pipe-rows");
    auto* columns = find<wxChoice>(page, "pipe-columns");
    auto* piece = find<wxChoice>(page, "pipe-piece");
    auto* status = find<wxStaticText>(page, "pipe-status");
    require(editor->IsShown() && !solution->IsShown(), "Empty custom board showed a stale solution.");
    for (unsigned int index = 0; index < columns->GetCount(); ++index)
    {
        require(columns->GetString(index) == wxString::Format("%u", 2 * index + 1), "Custom width can be even.");
    }
    select(rows, 0);
    select(columns, 0);
    require(page->board().rows() == 1 && page->board().columns() == 1 && page->board().portColumn() == 0,
        "Smallest custom size has incorrect dimensions or ports.");

    const auto mouse = [start](const wxEventType type)
    {
        wxMouseEvent event(type);
        event.SetPosition({start->GetClientSize().x / 2, start->GetClientSize().y / 2});
        start->ProcessWindowEvent(event);
    };
    const auto key = [start](const int code)
    {
        wxKeyEvent event(wxEVT_KEY_DOWN);
        event.m_keyCode = code;
        start->ProcessWindowEvent(event);
    };
    mouse(wxEVT_LEFT_DOWN);
    require(page->board().tiles[0][0] == (PipeNorth | PipeSouth), "Click did not place a straight pipe.");
    mouse(wxEVT_RIGHT_DOWN);
    require(page->board().tiles[0][0] == (PipeEast | PipeWest), "Right-click did not rotate the pipe.");
    click(page, "pipe-solve");
    waitForSearch(choice);
    require(solution->IsShown() && page->solution() && page->solution()->clockwiseTurns[0][0] == 1,
        "Custom solve did not display the rotation.");
    piece->SetStringSelection("Eraser");
    mouse(wxEVT_LEFT_DOWN);
    require(page->board().tiles[0][0] == 0 && !page->solution() && !solution->IsShown(),
        "Erasing a pipe did not clear its solution.");
    click(page, "pipe-solve");
    waitForSearch(choice);
    require(status->GetLabel().StartsWith("No closed path"), "An impossible custom board was reported as solved.");

    select(rows, 2);
    select(columns, 1);
    piece->SetStringSelection("Tee");
    key(WXK_RIGHT);
    key(WXK_SPACE);
    key('R');
    require(page->board().tiles[0][1] == (PipeNorth | PipeEast | PipeSouth), "Keyboard placement or rotation failed.");
    key(WXK_DELETE);
    require(page->board().tiles[0][1] == 0, "Delete did not erase the selected cell.");
    piece->SetStringSelection("Straight");
    key(WXK_SPACE);
    key(WXK_DOWN);
    key(WXK_SPACE);
    key(WXK_DOWN);
    key(WXK_SPACE);
    const auto custom = page->board().tiles;
    select(choice, 0);
    select(choice, 3);
    require(page->board().tiles == custom, "Changing variants discarded the custom board.");
    click(page, "pipe-solve");
    click(page, "pipe-cancel");
    waitForSearch(choice);
    require(status->GetLabel() == "Search cancelled." && !page->solution(), "Cancel left a stale custom solution.");
    click(page, "pipe-solve");
    waitForSearch(choice);
    require(page->solution() && page->solution()->clockwiseTurns[2][1] == 0, "Custom solve failed after cancellation.");
    select(columns, 2);
    require(page->board().tiles[2][1] == (PipeNorth | PipeSouth) && page->board().portColumn() == 2 && !page->solution(),
        "Resizing should preserve existing tiles, recenter the ports and clear the result.");

    select(rows, rows->GetCount() - 1);
    select(columns, columns->GetCount() - 1);
    piece->SetStringSelection("Cross");
    for (int step = 1; step < 31; ++step)
    {
        key(WXK_DOWN);
        key(WXK_RIGHT);
    }
    key(WXK_SPACE);
    auto* scroller = find<wxScrolledWindow>(page, "pipe-start");
    require(scroller->GetViewStart().x > 0 && scroller->GetViewStart().y > 0, "Keyboard selection did not scroll.");
    require(page->board().tiles.back().back() == 15, "The last cell of the scrollable grid could not be edited.");
    piece->SetStringSelection("Eraser");
    const int cell = scroller->FromDIP(28);
    const auto extent = scroller->GetVirtualSize();
    wxMouseEvent erase(wxEVT_LEFT_DOWN);
    erase.SetPosition(scroller->CalcScrolledPosition({(extent.x + 30 * cell) / 2, (extent.y + 30 * cell) / 2}));
    start->ProcessWindowEvent(erase);
    require(page->board().tiles.back().back() == 0, "Mouse editing missed the selected cell after scrolling.");
}
