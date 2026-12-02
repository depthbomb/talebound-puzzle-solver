#include "puzzles/pipe/solver.h"
#include "test_support.h"

#include <array>
#include <map>
#include <string_view>

int main()
{
    return runTests([]
    {
        const auto variants = pipeVariants();
        require(variants.size() == 3, "Expected three Pipe variants.");
        const int n = PipeNorth, e = PipeEast, s = PipeSouth, w = PipeWest;
        const int elbow = n|w, tee = n|e|w, vertical = n|s;
        const PipeBoard::Layout firstScreenshot = {
            {elbow, tee,   tee,      elbow, elbow},
            {elbow, elbow, elbow,    elbow, elbow},
            {vertical, 0,  vertical, 0,     vertical},
            {elbow, tee,   tee,      elbow, elbow},
            {0,     elbow, tee,      elbow, 0}
        };
        const PipeBoard::Layout firstTurns = {
            { 2,  2,  0,  3, -1},
            { 1,  0,  2,  0, -1},
            {-1, -1,  0, -1, -1},
            {-1, -1,  1,  3, -1},
            {-1, -1,  1,  0, -1}
        };
        require(variants[0].tiles == firstScreenshot && variants[0].portColumn() == 2, "Incorrect variant 1 layout.");
        const auto first = solvePipe(variants[0]);
        require(first && first->clockwiseTurns == firstTurns, "Variant 1 does not match the traced solution.");

        const auto& board = variants[1];
        require(board.rows() == 7 && board.columns() == 5, "Variant 2 has the wrong dimensions.");
        const auto solution = solvePipe(board);
        require(solution.has_value(), "Variant 2 has no solution.");
        const PipeBoard::Layout expectedTurns = {
            { 2,  2,  3, -1, -1},
            { 1,  1,  0, -1, -1},
            { 0,  2,  2,  3, -1},
            { 1,  0,  0,  0,  3},
            {-1, -1, -1, -1,  0},
            { 2,  3,  2,  1,  0},
            { 1,  0,  3, -1, -1}
        };
        require(solution->clockwiseTurns == expectedTurns, "Turn counts do not match the screenshot solution.");

        // Check the rendered tile orientations against the traced inlet-to-outlet diagram.
        const PipeBoard::Layout expectedPath = {
            {s|e, e|s|w, n|s|w, 0,     0},
            {n|s, n|e,   n|w,   0,     0},
            {n|s, s|e,   e|s|w, s|w,   0},
            {n|e, n|e|w, n|e|w, n|e|w, s|w},
            {0,   0,     0,     0,     n|s},
            {s|e, s|w,   s|e,   e|w,   n|w},
            {n|e, n|e|w, n|s|w, 0,     0}
        };
        for (int row = 0; row < board.rows(); ++row)
        {
            for (int col = 0; col < board.columns(); ++col)
            {
                const int turns = solution->clockwiseTurns[row][col];
                const int tile = turns < 0 ? 0 : rotatePipe(board.tiles[row][col], turns);
                require(tile == expectedPath[row][col], "A solved pipe faces the wrong direction.");
            }
        }

        auto blocked = board;
        blocked.tiles[4][4] = 0;
        require(!solvePipe(blocked), "A break between the inlet and outlet was accepted.");

        const auto& third = variants[2];
        require(third.rows() == 9 && third.columns() == 7, "Variant 3 has the wrong dimensions.");
        require(third.portColumn() == 3, "Variant 3 ports should be in column 4.");
        const std::array<std::string_view, 9> screenshot = {
            "LVLTLVL", "VVTLTVV", "TTLLLTT", "LVHVHVL", "LLTHTLV",
            "VTLTLTV", "TLTVLLH", "VLTLTTV", "LVLTLVL"
        };
        const std::map<char, int> openings = {{'L', n|w}, {'T', n|e|w}, {'V', n|s}, {'H', e|w}};
        for (int row = 0; row < third.rows(); ++row)
        {
            for (int col = 0; col < third.columns(); ++col)
            {
                require(third.tiles.at(row).at(col) == openings.at(screenshot[row][col]),
                    "Variant 3 has an incorrect starting pipe.");
            }
        }

        const auto thirdSolution = solvePipe(third);
        const PipeBoard::Layout thirdTurns = {
            {-1, -1, -1,  1,  3, -1, -1},
            {-1, -1, -1,  1,  3, -1, -1},
            {-1, -1, -1,  2,  0, -1, -1},
            {-1, -1, -1,  0, -1, -1, -1},
            {-1, -1, -1,  1, -1, -1, -1},
            {-1, -1,  2,  0,  3, -1, -1},
            {-1, -1,  1,  1,  0, -1, -1},
            {-1, -1,  1,  3, -1, -1, -1},
            {-1, -1,  1,  3, -1, -1, -1}
        };
        require(thirdSolution && thirdSolution->clockwiseTurns == thirdTurns,
            "Variant 3 rotations do not match the traced path.");

        PipeBoard custom;
        custom.resize(1, 1);
        custom.tiles[0][0] = e|w;
        const auto single = solvePipe(custom);
        require(single && single->clockwiseTurns[0][0] == 1, "A single horizontal pipe should turn once.");
        custom.resize(2, 4);
        require(custom.columns() == 1 && custom.rows() == 1, "Even widths should be rejected.");
        require(!solvePipe(PipeBoard{{{vertical, vertical}}}), "The solver accepted an even-width board.");
        custom.resize(31, 31);
        require(custom.portColumn() == 15 && custom.tiles[0][0] == (e|w), "Resizing lost a tile or moved a port.");
        for (auto& row : custom.tiles)
        {
            row[15] = vertical;
        }
        const auto large = solvePipe(custom);
        require(large && large->clockwiseTurns.back()[15] == 0, "The largest custom grid lost its outlet.");
        std::stop_source stop;
        stop.request_stop();
        require(!solvePipe(custom, stop.get_token()), "A cancelled search returned a solution.");
    });
}
