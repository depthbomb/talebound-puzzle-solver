#pragma once

#include "puzzles/pipe/solver.h"

#include <wx/scrolwin.h>

enum class PipeEdit { Place, Rotate, Erase };
wxDECLARE_EVENT(wxEVT_PIPE_EDIT, wxCommandEvent);

class PipeGrid final : public wxScrolledWindow
{
private:
    PipeBoard m_board;
    std::optional<PipeSolution> m_solution;
    wxPoint m_cursor{0, 0};
    bool m_editable = false;

public:
    PipeGrid(wxWindow* parent, const wxString& name);
    void setBoard(const PipeBoard& board, const std::optional<PipeSolution>& solution, bool editable = false);

private:
    wxRect boardRect() const;
    void paint(wxPaintEvent& event);
    void mouseDown(wxMouseEvent& event);
    void keyDown(wxKeyEvent& event);
    void edit(PipeEdit action);
};
