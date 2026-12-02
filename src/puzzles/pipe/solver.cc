#include "puzzles/pipe/solver.h"

#include <algorithm>
#include <iterator>
#include <utility>

namespace
{
    constexpr int Elbow      = PipeNorth | PipeWest;
    constexpr int Tee        = PipeWest | PipeNorth | PipeEast;
    constexpr int Horizontal = PipeWest | PipeEast;
    constexpr int Vertical   = PipeNorth | PipeSouth;

    const PipeBoard Variants[] = {
        {{
            {Elbow, Tee,   Tee,      Elbow, Elbow},
            {Elbow, Elbow, Elbow,    Elbow, Elbow},
            {Vertical, 0,  Vertical, 0,     Vertical},
            {Elbow, Tee,   Tee,      Elbow, Elbow},
            {0,     Elbow, Tee,      Elbow, 0}
        }},
        {{
            {Elbow,      Tee,        Tee,      Vertical,   Horizontal},
            {Horizontal, Elbow,      Elbow,    0,          Elbow},
            {Vertical,   Elbow,      Tee,      Elbow,      0},
            {Elbow,      Tee,        Tee,      Tee,        Elbow},
            {0,          Horizontal, 0,        0,          Vertical},
            {Elbow,      Elbow,      Elbow,    Vertical,   Elbow},
            {Elbow,      Tee,        Tee,      Vertical,   Vertical}
        }},
        {{
            {Elbow,    Vertical, Elbow,      Tee,        Elbow,      Vertical, Elbow},
            {Vertical, Vertical, Tee,        Elbow,      Tee,        Vertical, Vertical},
            {Tee,      Tee,      Elbow,      Elbow,      Elbow,      Tee,      Tee},
            {Elbow,    Vertical, Horizontal, Vertical,   Horizontal, Vertical, Elbow},
            {Elbow,    Elbow,    Tee,        Horizontal, Tee,        Elbow,    Vertical},
            {Vertical, Tee,      Elbow,      Tee,        Elbow,      Tee,      Vertical},
            {Tee,      Elbow,    Tee,        Vertical,   Elbow,      Elbow,    Horizontal},
            {Vertical, Elbow,    Tee,        Elbow,      Tee,        Tee,      Vertical},
            {Elbow,    Vertical, Elbow,      Tee,        Elbow,      Vertical, Elbow}
        }}
    };

    void tracePipes(PipeBoard::Layout& remaining, const int portColumn, const bool followOpenings)
    {
        const int rows    = static_cast<int>(remaining.size());
        const int columns = static_cast<int>(remaining.front().size());
        std::vector<std::pair<int, int>> pending{{0, portColumn}};
        while (!pending.empty())
        {
            const auto [row, column] = pending.back();
            pending.pop_back();
            const int tile = std::exchange(remaining[row][column], 0);
            if (tile == 0)
            {
                continue;
            }

            if (row > 0 && (!followOpenings || (tile & PipeNorth)))
            {
                pending.emplace_back(row - 1, column);
            }

            if (row + 1 < rows && (!followOpenings || (tile & PipeSouth)))
            {
                pending.emplace_back(row + 1, column);
            }

            if (column > 0 && (!followOpenings || (tile & PipeWest)))
            {
                pending.emplace_back(row, column - 1);
            }

            if (column + 1 < columns && (!followOpenings || (tile & PipeEast)))
            {
                pending.emplace_back(row, column + 1);
            }
        }
    }

    bool fitTiles(const PipeBoard& board, PipeBoard::Layout& path, PipeSolution& solution, const int index,
        const std::stop_token& stop)
    {
        if (stop.stop_requested())
        {
            return false;
        }

        if (index == board.rows() * board.columns())
        {
            // Matched edges can still form isolated loops. Only the inlet network belongs in the solution.
            auto remaining = path;
            tracePipes(remaining, board.portColumn(), true);
            return std::ranges::all_of(remaining, [](const auto& row)
            {
                return std::ranges::all_of(row, [](const int tile) { return tile == 0; });
            });
        }

        const int row    = index / board.columns();
        const int column = index % board.columns();
        const int start  = board.tiles[row][column];
        const bool north = row == 0 ? column == board.portColumn() : (path[row - 1][column] & PipeSouth) != 0;
        const bool west  = column > 0 && (path[row][column - 1] & PipeEast);

        // An unused tile contributes no openings to the connected path and stays as pictured.
        for (int turns = PipeSolution::Unused; turns < 4; ++turns)
        {
            const int tile = turns == PipeSolution::Unused ? 0 : rotatePipe(start, turns);
            if (turns >= 0 && (start == 0 || (turns > 0 && tile == start)))
            {
                break;
            }

            if (((tile & PipeNorth) != 0) != north || ((tile & PipeWest) != 0) != west)
            {
                continue;
            }

            if (column == board.columns() - 1 && (tile & PipeEast))
            {
                continue;
            }

            if (row == board.rows() - 1 && ((tile & PipeSouth) != 0) != (column == board.portColumn()))
            {
                continue;
            }

            path[row][column]                    = tile;
            solution.clockwiseTurns[row][column] = turns;
            if (fitTiles(board, path, solution, index + 1, stop))
            {
                return true;
            }
        }

        return false;
    }
}

int PipeBoard::rows() const
{
    return static_cast<int>(tiles.size());
}

int PipeBoard::columns() const
{
    return tiles.empty() ? 0 : static_cast<int>(tiles.front().size());
}

int PipeBoard::portColumn() const
{
    return columns() / 2;
}

void PipeBoard::resize(const int rows, const int columns)
{
    if (rows < 1 || columns < 1 || columns % 2 == 0)
    {
        return;
    }

    tiles.resize(rows);
    for (auto& row : tiles)
    {
        row.resize(columns);
    }
}

std::span<const PipeBoard> pipeVariants()
{
    return Variants;
}

int rotatePipe(int openings, const int clockwiseTurns)
{
    for (int turn = 0; turn < clockwiseTurns; ++turn)
    {
        openings = ((openings << 1) & 15) | (openings >> 3);
    }

    return openings;
}

std::optional<PipeSolution> solvePipe(const PipeBoard& board, const std::stop_token stop)
{
    const int columns = board.columns();
    if (columns % 2 == 0 || stop.stop_requested())
    {
        return std::nullopt;
    }

    if (!std::ranges::all_of(board.tiles, [columns](const auto& row) { return std::ssize(row) == columns; }))
    {
        return std::nullopt;
    }

    if (board.tiles.front()[board.portColumn()] == 0 || board.tiles.back()[board.portColumn()] == 0)
    {
        return std::nullopt;
    }

    // Rotation cannot connect groups separated by empty cells.
    auto disconnected = board.tiles;
    tracePipes(disconnected, board.portColumn(), false);
    if (disconnected.back()[board.portColumn()] != 0)
    {
        return std::nullopt;
    }

    PipeBoard candidates = board;
    for (int row = 0; row < board.rows(); ++row)
    {
        for (int col = 0; col < columns; ++col)
        {
            if (disconnected[row][col] != 0)
            {
                candidates.tiles[row][col] = 0;
            }
        }
    }

    PipeBoard::Layout path(board.rows(), std::vector<int>(columns));
    PipeSolution solution{path};
    if (fitTiles(candidates, path, solution, 0, stop))
    {
        return solution;
    }

    return std::nullopt;
}
