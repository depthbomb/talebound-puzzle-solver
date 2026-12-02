#include "puzzles/pipe/pipe_panel.h"

#include "puzzles/pipe/pipe_grid.h"

#include <array>
#include <exception>
#include <wx/button.h>
#include <wx/choice.h>
#include <wx/sizer.h>
#include <wx/statbox.h>
#include <wx/stattext.h>
#include <wx/thread.h>

namespace
{
    constexpr int MaxDimension = 31;
    constexpr char SolutionHint[] = "Each number shows how many clockwise quarter-turns to make. Leave gray pipes as they are.";
    constexpr char EditHint[] = "Click to place a piece. Right-click to rotate it. Choose Eraser to remove it.";

    struct Piece
    {
        const char* name;
        int openings;
    };

    constexpr std::array<Piece, 5> Pieces = {{
        {"Straight", PipeNorth | PipeSouth},
        {"Elbow", PipeNorth | PipeWest},
        {"Tee", PipeNorth | PipeEast | PipeWest},
        {"Cross", PipeNorth | PipeEast | PipeSouth | PipeWest},
        {"Eraser", 0}
    }};
}

PipePanel::PipePanel(wxWindow* parent) : wxPanel(parent)
{
    SetName("pipe-panel");
    m_custom.resize(5, 5);
    const int gap = FromDIP(12);
    auto* layout  = new wxBoxSizer(wxVERTICAL);
    {
        auto* variants = new wxBoxSizer(wxHORIZONTAL);
        variants->Add(new wxStaticText(this, wxID_ANY, "&Variant:"), 0, wxALIGN_CENTER_VERTICAL | wxRIGHT, gap);
        m_variant = new wxChoice(this, wxID_ANY);
        m_variant->SetName("pipe-variant");
        for (std::size_t index = 0; index < pipeVariants().size(); ++index)
        {
            m_variant->Append(wxString::Format("%zu", index + 1));
        }

        m_variant->Append("Custom");
        m_variant->SetSelection(0);
        variants->Add(m_variant);
        layout->Add(variants, 0, wxALL, gap);
    }

    createEditor();
    layout->Add(m_editor, 0, wxEXPAND | wxLEFT | wxRIGHT | wxBOTTOM, gap);
    auto* boards   = new wxGridSizer(1, 2, 0, gap);
    auto* starting = new wxStaticBoxSizer(wxVERTICAL, this, "Starting grid");
    m_startGrid    = new PipeGrid(starting->GetStaticBox(), "pipe-start");
    starting->Add(m_startGrid, 1, wxEXPAND | wxALL, gap);
    boards->Add(starting, 0, wxEXPAND);

    auto* solved = new wxStaticBoxSizer(wxVERTICAL, this, "Solution");
    m_solvedGrid = new PipeGrid(solved->GetStaticBox(), "pipe-solution");
    solved->Add(m_solvedGrid, 1, wxEXPAND | wxALL, gap);
    boards->Add(solved, 0, wxEXPAND);
    layout->Add(boards, 1, wxEXPAND | wxLEFT | wxRIGHT | wxBOTTOM, gap);
    m_hint = new wxStaticText(this, wxID_ANY, "");
    m_hint->SetName("pipe-status");
    layout->Add(m_hint, 0, wxLEFT | wxRIGHT | wxBOTTOM, gap);
    SetSizer(layout);

    Bind(wxEVT_THREAD, &PipePanel::finishSolve, this);
    m_startGrid->Bind(wxEVT_PIPE_EDIT, &PipePanel::editTile, this);
    m_variant->Bind(wxEVT_CHOICE, [this](wxCommandEvent&)
    {
        selectVariant();
    });
    selectVariant();
}

PipePanel::~PipePanel()
{
    m_worker.request_stop();
    if (m_worker.joinable())
    {
        m_worker.join();
    }
}

void PipePanel::createEditor()
{
    const int gap = FromDIP(8);
    m_editor = new wxPanel(this);
    m_editor->SetName("pipe-editor");
    auto* tools = new wxBoxSizer(wxHORIZONTAL);
    const auto addChoice = [&](const wxString& label, const wxString& name)
    {
        tools->Add(new wxStaticText(m_editor, wxID_ANY, label), 0, wxALIGN_CENTER_VERTICAL | wxRIGHT, gap);
        auto* choice = new wxChoice(m_editor, wxID_ANY);
        choice->SetName(name);
        tools->Add(choice, 0, wxRIGHT, gap * 2);
        return choice;
    };
    m_rows    = addChoice("&Rows:", "pipe-rows");
    m_columns = addChoice("&Columns:", "pipe-columns");
    m_piece   = addChoice("&Piece:", "pipe-piece");
    for (int size = 1; size <= MaxDimension; ++size)
    {
        m_rows->Append(wxString::Format("%d", size));
        if (size % 2 == 1)
        {
            m_columns->Append(wxString::Format("%d", size));
        }
    }

    m_rows->SetSelection(m_custom.rows() - 1);
    m_columns->SetSelection(m_custom.columns() / 2);
    for (const auto& piece : Pieces)
    {
        m_piece->Append(piece.name);
    }

    m_piece->SetSelection(0);
    m_solve  = new wxButton(m_editor, wxID_ANY, "&Solve");
    m_cancel = new wxButton(m_editor, wxID_ANY, "Cancel");
    m_solve->SetName("pipe-solve");
    m_cancel->SetName("pipe-cancel");
    tools->Add(m_solve, 0, wxRIGHT, gap);
    tools->Add(m_cancel);
    m_editor->SetSizer(tools);

    const auto resize = [this](wxCommandEvent&)
    {
        m_custom.resize(m_rows->GetSelection() + 1, 2 * m_columns->GetSelection() + 1);
        m_solution.reset();
        refreshBoards(EditHint);
    };
    m_rows->Bind(wxEVT_CHOICE, resize);
    m_columns->Bind(wxEVT_CHOICE, resize);
    m_solve->Bind(wxEVT_BUTTON, [this](wxCommandEvent&) { startSolve(); });
    m_cancel->Bind(wxEVT_BUTTON, [this](wxCommandEvent&)
    {
        m_worker.request_stop();
        m_cancel->Disable();
        m_hint->SetLabel("Cancelling search...");
    });
}

bool PipePanel::isCustom() const
{
    return m_variant->GetSelection() == static_cast<int>(pipeVariants().size());
}

const PipeBoard& PipePanel::board() const
{
    return isCustom() ? m_custom : pipeVariants()[m_variant->GetSelection()];
}

const std::optional<PipeSolution>& PipePanel::solution() const
{
    return m_solution;
}

void PipePanel::selectVariant()
{
    m_editor->Show(isCustom());
    m_startGrid->SetToolTip(isCustom() ? "Arrow keys select a cell. Space places, R rotates, Delete erases." : "");
    m_solution = isCustom() ? std::nullopt : solvePipe(board());
    refreshBoards(isCustom() ? EditHint : SolutionHint);
}

void PipePanel::editTile(wxCommandEvent& event)
{
    if (!isCustom() || m_worker.joinable())
    {
        return;
    }

    const int index = event.GetInt();
    if (index < 0 || index >= m_custom.rows() * m_custom.columns())
    {
        return;
    }

    int& tile = m_custom.tiles[index / m_custom.columns()][index % m_custom.columns()];
    int updated = 0;
    switch (static_cast<PipeEdit>(event.GetExtraLong()))
    {
    case PipeEdit::Place:
        updated = Pieces[m_piece->GetSelection()].openings;
        break;
    case PipeEdit::Rotate:
        updated = rotatePipe(tile, 1);
        break;
    case PipeEdit::Erase:
        break;
    default:
        return;
    }

    if (tile != updated)
    {
        tile = updated;
        m_solution.reset();
        refreshBoards(EditHint);
    }
}

void PipePanel::refreshBoards(const wxString& hint)
{
    const bool searching = m_worker.joinable();
    m_variant->Enable(!searching);
    m_rows->Enable(!searching);
    m_columns->Enable(!searching);
    m_piece->Enable(!searching);
    m_solve->Show(!searching);
    m_cancel->Show(searching);
    m_cancel->Enable(searching);
    m_startGrid->setBoard(board(), std::nullopt, isCustom() && !searching);
    m_solvedGrid->Show(m_solution.has_value());
    if (m_solution)
    {
        m_solvedGrid->setBoard(board(), m_solution);
    }

    m_hint->SetLabel(hint);
    m_editor->Layout();
    Layout();
}

void PipePanel::startSolve()
{
    if (!isCustom() || m_worker.joinable())
    {
        return;
    }

    m_solution.reset();
    m_worker = std::jthread([this, input = m_custom](const std::stop_token stop)
    {
        auto* event = new wxThreadEvent(wxEVT_THREAD);
        try
        {
            event->SetPayload(solvePipe(input, stop));
        }
        catch (const std::exception&)
        {
            event->SetInt(1);
        }
        wxQueueEvent(this, event);
    });
    refreshBoards("Searching for a closed path...");
}

void PipePanel::finishSolve(wxThreadEvent& event)
{
    const bool cancelled = m_worker.get_stop_token().stop_requested();
    m_worker.join();
    if (cancelled || event.GetInt() != 0)
    {
        refreshBoards(cancelled ? "Search cancelled." : "Search failed. Try again.");
        return;
    }

    m_solution = event.GetPayload<std::optional<PipeSolution>>();
    refreshBoards(m_solution ? SolutionHint : "No closed path connects the inlet and outlet.");
}
