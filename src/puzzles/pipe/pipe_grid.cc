#include "puzzles/pipe/pipe_grid.h"

#include <algorithm>
#include <wx/dcbuffer.h>
#include <wx/settings.h>

wxDEFINE_EVENT(wxEVT_PIPE_EDIT, wxCommandEvent);

namespace
{
    const wxColour StartingPipe(59, 76, 88);
    const wxColour ConnectedPipe(12, 98, 126);
    const wxColour UnusedPipe(184, 194, 199);

    void centeredText(wxDC& dc, const wxString& label, const int x, const int y)
    {
        const auto extent = dc.GetTextExtent(label);
        dc.DrawText(label, x - extent.x / 2, y - extent.y / 2);
    }

    void drawTile(wxDC& dc, const wxRect& rect, const int openings, const wxColour& color, const int turns)
    {
        const int x     = rect.x + rect.width / 2;
        const int y     = rect.y + rect.height / 2;
        const int width = std::max(1, rect.width / 5);
        wxPen pen(color, width);
        pen.SetCap(wxCAP_BUTT);
        dc.SetPen(pen);
        if (openings & PipeNorth)
        {
            dc.DrawLine(x, y, x, rect.y);
        }

        if (openings & PipeEast)
        {
            dc.DrawLine(x, y, rect.x + rect.width, y);
        }

        if (openings & PipeSouth)
        {
            dc.DrawLine(x, y, x, rect.y + rect.height);
        }

        if (openings & PipeWest)
        {
            dc.DrawLine(x, y, rect.x, y);
        }

        dc.SetPen(*wxTRANSPARENT_PEN);
        dc.SetBrush(wxBrush(color));
        const int radius = turns == PipeSolution::Unused ? width / 2 : dc.GetCharHeight() / 2 + 2;
        dc.DrawCircle(x, y, radius);
        if (turns != PipeSolution::Unused)
        {
            dc.SetTextForeground(*wxWHITE);
            centeredText(dc, wxString::Format("%d", turns), x, y);
        }
    }
}

PipeGrid::PipeGrid(wxWindow* parent, const wxString& name) : wxScrolledWindow(parent, wxID_ANY, wxDefaultPosition,
    wxDefaultSize, wxHSCROLL | wxVSCROLL | wxWANTS_CHARS)
{
    SetName(name);
    SetMinSize(FromDIP(wxSize(235, 325)));
    SetBackgroundStyle(wxBG_STYLE_PAINT);
    SetScrollRate(FromDIP(12), FromDIP(12));
    Bind(wxEVT_PAINT, &PipeGrid::paint, this);
    Bind(wxEVT_LEFT_DOWN, &PipeGrid::mouseDown, this);
    Bind(wxEVT_RIGHT_DOWN, &PipeGrid::mouseDown, this);
    Bind(wxEVT_KEY_DOWN, &PipeGrid::keyDown, this);
    Bind(wxEVT_SIZE, [this](wxSizeEvent& event)
    {
        Refresh();
        event.Skip();
    });
    const auto focusChanged = [this](wxFocusEvent& event)
    {
        Refresh();
        event.Skip();
    };
    Bind(wxEVT_SET_FOCUS, focusChanged);
    Bind(wxEVT_KILL_FOCUS, focusChanged);
}

void PipeGrid::setBoard(const PipeBoard& board, const std::optional<PipeSolution>& solution, const bool editable)
{
    const bool resized = board.rows() != m_board.rows() || board.columns() != m_board.columns();
    m_board    = board;
    m_solution = solution;
    m_editable = editable;
    if (resized)
    {
        m_cursor = {0, 0};
        Scroll(0, 0);
    }

    const int cell = FromDIP(28);
    SetVirtualSize(m_board.columns() * cell + 2 * FromDIP(8),
        m_board.rows() * cell + 2 * (GetCharHeight() + FromDIP(16)));
    Refresh();
}

wxRect PipeGrid::boardRect() const
{
    const auto size = GetVirtualSize();
    const int pad   = FromDIP(8);
    const int cell  = std::min((size.x - 2 * pad) / m_board.columns(),
        (size.y - 2 * (GetCharHeight() + 2 * pad)) / m_board.rows());
    const int width  = m_board.columns() * cell;
    const int height = m_board.rows() * cell;
    return {(size.x - width) / 2, (size.y - height) / 2, width, height};
}

void PipeGrid::paint(wxPaintEvent&)
{
    wxAutoBufferedPaintDC dc(this);
    PrepareDC(dc);
    dc.SetBackground(*wxWHITE_BRUSH);
    dc.Clear();
    if (m_board.rows() == 0)
    {
        return;
    }

    dc.SetFont(GetFont().Bold());
    const wxRect rect = boardRect();
    const int cell    = rect.width / m_board.columns();
    const int pad     = FromDIP(8);
    const int portX   = rect.x + m_board.portColumn() * cell + cell / 2;
    const int bottom  = rect.y + rect.height;
    wxPen portPen(m_solution ? ConnectedPipe : StartingPipe, std::max(1, cell / 5));
    portPen.SetCap(wxCAP_BUTT);
    dc.SetPen(portPen);
    dc.DrawLine(portX, rect.y - pad, portX, rect.y);
    dc.DrawLine(portX, bottom, portX, bottom + pad);
    dc.SetTextForeground(StartingPipe);
    centeredText(dc, "Inlet", portX, rect.y - pad - dc.GetCharHeight() / 2 - 2);
    centeredText(dc, "Outlet", portX, bottom + pad + dc.GetCharHeight() / 2 + 2);

    const wxPen border(wxColour(215, 222, 225));
    for (int row = 0; row < m_board.rows(); ++row)
    {
        for (int col = 0; col < m_board.columns(); ++col)
        {
            const int start = m_board.tiles[row][col];
            if (start == 0 && !m_editable)
            {
                continue;
            }

            const wxRect tile(rect.x + col * cell, rect.y + row * cell, cell, cell);
            dc.SetPen(border);
            dc.SetBrush(*wxTRANSPARENT_BRUSH);
            dc.DrawRectangle(tile);
            if (start != 0)
            {
                const int turns = m_solution ? m_solution->clockwiseTurns[row][col] : PipeSolution::Unused;
                const bool used = turns != PipeSolution::Unused;
                const auto& color = used ? ConnectedPipe : (m_solution ? UnusedPipe : StartingPipe);
                drawTile(dc, tile, used ? rotatePipe(start, turns) : start, color, turns);
            }
        }
    }

    if (m_editable && HasFocus())
    {
        dc.SetPen(wxPen(wxSystemSettings::GetColour(wxSYS_COLOUR_HIGHLIGHT), FromDIP(2)));
        dc.SetBrush(*wxTRANSPARENT_BRUSH);
        dc.DrawRectangle(rect.x + m_cursor.x * cell + 1, rect.y + m_cursor.y * cell + 1, cell - 2, cell - 2);
    }
}

void PipeGrid::mouseDown(wxMouseEvent& event)
{
    if (!m_editable)
    {
        event.Skip();
        return;
    }

    const auto point = CalcUnscrolledPosition(event.GetPosition());
    const auto rect  = boardRect();
    if (!rect.Contains(point))
    {
        return;
    }

    const int cell = rect.width / m_board.columns();
    m_cursor = {(point.x - rect.x) / cell, (point.y - rect.y) / cell};
    SetFocus();
    edit(event.RightDown() ? PipeEdit::Rotate : PipeEdit::Place);
    Refresh();
}

void PipeGrid::keyDown(wxKeyEvent& event)
{
    if (!m_editable)
    {
        event.Skip();
        return;
    }

    switch (event.GetKeyCode())
    {
    case WXK_LEFT:
        m_cursor.x = std::max(0, m_cursor.x - 1);
        break;
    case WXK_RIGHT:
        m_cursor.x = std::min(m_board.columns() - 1, m_cursor.x + 1);
        break;
    case WXK_UP:
        m_cursor.y = std::max(0, m_cursor.y - 1);
        break;
    case WXK_DOWN:
        m_cursor.y = std::min(m_board.rows() - 1, m_cursor.y + 1);
        break;
    case WXK_SPACE:
        edit(PipeEdit::Place);
        return;
    case 'R':
        edit(PipeEdit::Rotate);
        return;
    case WXK_DELETE:
        edit(PipeEdit::Erase);
        return;
    default:
        event.Skip();
        return;
    }

    const auto rect = boardRect();
    const int cell  = rect.width / m_board.columns();
    const auto top  = CalcScrolledPosition({rect.x + m_cursor.x * cell, rect.y + m_cursor.y * cell});
    const auto view = GetClientSize();
    const auto offset = CalcUnscrolledPosition({0, 0});
    int unitX, unitY;
    GetScrollPixelsPerUnit(&unitX, &unitY);
    const int dx = std::min(0, top.x) + std::max(0, top.x + cell - view.x);
    const int dy = std::min(0, top.y) + std::max(0, top.y + cell - view.y);
    Scroll((offset.x + dx + unitX - 1) / unitX, (offset.y + dy + unitY - 1) / unitY);
    Refresh();
}

void PipeGrid::edit(const PipeEdit action)
{
    wxCommandEvent event(wxEVT_PIPE_EDIT, GetId());
    event.SetEventObject(this);
    event.SetInt(m_cursor.y * m_board.columns() + m_cursor.x);
    event.SetExtraLong(static_cast<long>(action));
    ProcessWindowEvent(event);
}
