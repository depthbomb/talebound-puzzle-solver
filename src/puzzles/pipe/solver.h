#pragma once

#include <optional>
#include <span>
#include <stop_token>
#include <vector>

enum PipeOpening
{
    PipeNorth = 1,
    PipeEast  = 2,
    PipeSouth = 4,
    PipeWest  = 8
};

struct PipeBoard
{
public:
    typedef std::vector<std::vector<int>> Layout;

    Layout tiles;
    int rows() const;
    int columns() const;
    int portColumn() const;
    void resize(int rows, int columns);
};

struct PipeSolution
{
public:
    static constexpr int Unused = -1;
    PipeBoard::Layout clockwiseTurns;
};

std::span<const PipeBoard> pipeVariants();
int rotatePipe(int openings, int clockwiseTurns);
std::optional<PipeSolution> solvePipe(const PipeBoard& board, std::stop_token stop = {});
