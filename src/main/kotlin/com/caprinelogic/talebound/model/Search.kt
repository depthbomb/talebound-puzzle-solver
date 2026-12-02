package com.caprinelogic.talebound.model

internal class SearchLimit : RuntimeException("Search timed out. Increase the time limit and try again.")

internal class Search(private val seconds: Int = 30) {
    private val start = System.nanoTime()

    internal fun check() {
        if (Thread.currentThread().isInterrupted) {
            throw InterruptedException()
        }

        if (System.nanoTime() - start >= seconds * 1_000_000_000L) {
            throw SearchLimit()
        }
    }
}
