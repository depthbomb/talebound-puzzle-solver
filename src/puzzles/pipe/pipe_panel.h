#pragma once

#include "puzzles/pipe/solver.h"

#include <thread>
#include <wx/panel.h>

class PipeGrid;
class wxButton;
class wxChoice;
class wxStaticText;
class wxThreadEvent;

class PipePanel final : public wxPanel
{
private:
    PipeBoard m_custom;
    std::optional<PipeSolution> m_solution;
    std::jthread m_worker;

    wxChoice* m_variant     = nullptr;
    wxPanel* m_editor       = nullptr;
    wxChoice* m_rows        = nullptr;
    wxChoice* m_columns     = nullptr;
    wxChoice* m_piece       = nullptr;
    wxButton* m_solve       = nullptr;
    wxButton* m_cancel      = nullptr;
    PipeGrid* m_startGrid   = nullptr;
    PipeGrid* m_solvedGrid  = nullptr;
    wxStaticText* m_hint    = nullptr;

public:
    explicit PipePanel(wxWindow* parent);
    ~PipePanel() override;

    const PipeBoard& board() const;
    const std::optional<PipeSolution>& solution() const;

private:
    bool isCustom() const;
    void createEditor();
    void selectVariant();
    void editTile(wxCommandEvent& event);
    void startSolve();
    void finishSolve(wxThreadEvent& event);
    void refreshBoards(const wxString& hint);
};
