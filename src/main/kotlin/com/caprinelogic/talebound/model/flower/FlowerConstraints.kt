package com.caprinelogic.talebound.model.flower

import com.caprinelogic.talebound.model.Search

import kotlin.math.abs

// A small Boolean solver for the flower routing constraints. Variables are numbered from one.
// A positive literal selects a variable, and a negative literal excludes it.
internal class FlowerConstraints(variableCount: Int, private val search: Search) {
    private val clauses = mutableListOf<IntArray>()
    private val watches = Array(2 * (variableCount + 1)) { WatchList() }
    private val values = IntArray(variableCount + 1) { -1 }
    private val levels = IntArray(values.size)
    private val reasons = IntArray(values.size) { -1 }
    private val scores = DoubleArray(values.size)
    private val phase = BooleanArray(values.size)

    private val trail = IntArray(variableCount)
    private var trailSize = 0
    private val decisionStarts = IntArray(variableCount)
    private var decisionLevel = 0
    private var nextToPropagate = 0
    private var increment = 1.0
    private var consistent = true

    internal fun selected(variable: Int): Boolean = values[variable] == 1

    private fun watch(literal: Int): WatchList = watches[2 * abs(literal) + if (literal < 0) 1 else 0]

    private fun value(literal: Int): Int {
        val set = values[abs(literal)]
        return if (set < 0 || literal > 0) set else 1 - set
    }

    private fun assign(literal: Int, reason: Int): Boolean {
        val variable = abs(literal)
        if (values[variable] >= 0) {
            return value(literal) == 1
        }

        phase[variable] = literal > 0
        values[variable] = if (literal > 0) 1 else 0
        levels[variable] = decisionLevel
        reasons[variable] = reason
        trail[trailSize++] = literal
        return true
    }

    internal fun clause(vararg literals: Int) {
        addClause(literals)
    }

    private fun addClause(literals: IntArray) {
        val index = clauses.size

        clauses += literals

        for (literal in literals) {
            scores[abs(literal)] += 0.001
        }

        when (literals.size) {
            0 -> consistent = false
            1 -> consistent = assign(literals[0], index) && consistent
            else -> {
                watch(literals[0]).add(index)
                watch(literals[1]).add(index)
            }
        }
    }

    private fun propagate(): Int {
        while (nextToPropagate < trailSize) {
            if (nextToPropagate % 128 == 0) {
                search.check()
            }

            val failed = -trail[nextToPropagate++]
            val watching = watch(failed)

            var i = 0
            while (i < watching.size) {
                val index = watching[i]
                val clause = clauses[index]
                if (clause[0] == failed) {
                    clause[0] = clause[1]
                    clause[1] = failed
                }

                if (value(clause[0]) == 1) {
                    i++
                    continue
                }

                var replacement = 2
                while (replacement < clause.size && value(clause[replacement]) == 0) {
                    replacement++
                }

                if (replacement < clause.size) {
                    clause[1] = clause[replacement]
                    clause[replacement] = failed

                    watch(clause[1]).add(index)

                    watching.removeAt(i)
                    continue
                }

                if (!assign(clause[0], index)) {
                    return index
                }

                i++
            }
        }

        return -1
    }

    private fun backtrack(level: Int) {
        if (level >= decisionLevel) {
            return
        }

        val keep = decisionStarts[level]
        for (i in keep until trailSize) {
            values[abs(trail[i])] = -1
        }

        trailSize = keep
        decisionLevel = level
        nextToPropagate = minOf(nextToPropagate, keep)
    }

    internal fun requireConnections(boundaries: List<IntArray>) {
        backtrack(0)

        for (boundary in boundaries) {
            addClause(boundary)
        }

        // The new watches also need to see assignments fixed at level zero.
        nextToPropagate = 0
    }

    private fun learn(initialConflict: Int): IntArray {
        val seen = BooleanArray(values.size)
        val learned = mutableListOf(0)
        var unresolved = 0
        var pivot = 0
        var cursor = trailSize
        var conflict = initialConflict

        // Resolve backwards until the clause has only one literal from this decision level.
        do {
            for (literal in clauses[conflict]) {
                val variable = abs(literal)
                if (variable == abs(pivot) || seen[variable] || levels[variable] == 0) {
                    continue
                }

                seen[variable] = true
                scores[variable] += increment

                if (levels[variable] == decisionLevel) {
                    unresolved++
                } else {
                    learned += literal
                }
            }

            do {
                pivot = trail[--cursor]
            } while (!seen[abs(pivot)])

            seen[abs(pivot)] = false
            conflict = reasons[abs(pivot)]
            unresolved--
        } while (unresolved > 0)

        learned[0] = -pivot
        if (learned.size > 1) {
            val highest = (1..learned.lastIndex).maxBy { levels[abs(learned[it])] }
            val swap = learned[1]

            learned[1] = learned[highest]
            learned[highest] = swap
        }

        increment /= 0.95
        if (increment > 1e100) {
            for (v in scores.indices) {
                scores[v] *= 1e-100
            }

            increment *= 1e-100
        }

        return learned.toIntArray()
    }

    private fun nextVariable(): Int {
        var choice = 0
        for (variable in 1 until values.size) {
            if (values[variable] < 0 && (choice == 0 || scores[variable] > scores[choice])) {
                choice = variable
            }
        }

        return choice
    }

    internal fun solve(): Boolean {
        var conflicts = 0
        var restartAt = 128
        while (consistent) {
            search.check()

            val conflict = propagate()
            if (conflict >= 0) {
                if (decisionLevel == 0) {
                    return false
                }

                val learned = learn(conflict)
                val level = if (learned.size == 1) 0 else levels[abs(learned[1])]
                backtrack(level)

                val reason = clauses.size
                addClause(learned)
                consistent = assign(learned[0], reason) && consistent

                if (++conflicts >= restartAt) {
                    backtrack(0)
                    conflicts = 0
                    restartAt += 64
                }
                continue
            }

            val choice = nextVariable()
            if (choice == 0) {
                return true
            }

            decisionStarts[decisionLevel++] = trailSize
            assign(if (phase[choice]) choice else -choice, -1)
        }

        return false
    }
}

// Propagation moves watches between lists. Order is irrelevant, so removal can
// fill the vacated slot with the last clause and leave the cursor in place.
private class WatchList {
    private var clauses = IntArray(4)
    var size = 0
        private set

    operator fun get(index: Int): Int = clauses[index]

    fun add(clause: Int) {
        if (size == clauses.size) {
            clauses = clauses.copyOf(size * 2)
        }

        clauses[size++] = clause
    }

    fun removeAt(index: Int) {
        clauses[index] = clauses[--size]
    }
}
