package com.example.data

import java.util.Locale

/**
 * Shared global search normalization, tokenization, and relevance matching utility
 * used across MetaTools flag search boxes so behavior stays consistent everywhere:
 * - Case-insensitive matching
 * - Treats underscores, hyphens, dots, and slashes equivalently to spaces
 * - Supports exact, prefix, suffix, partial, and multi-token matching
 * - Computes consistent relevance scores so exact/prefix matches rank above partial hits
 */
object FlagSearchMatcher {

    /**
     * Normalizes [raw] into lowercase single-space-separated tokens where `_`, `-`, `.`, and `/`
     * are treated identically to spaces.
     */
    fun normalize(raw: String): String {
        if (raw.isEmpty()) return ""
        val sb = StringBuilder(raw.length)
        var prevSpace = false
        for (ch in raw.lowercase(Locale.ROOT)) {
            val mapped = if (ch == '_' || ch == '-' || ch == '.' || ch == '/') ' ' else ch
            if (mapped.isWhitespace()) {
                if (!prevSpace && sb.isNotEmpty()) {
                    sb.append(' ')
                    prevSpace = true
                }
            } else {
                sb.append(mapped)
                prevSpace = false
            }
        }
        if (sb.isNotEmpty() && sb[sb.length - 1] == ' ') {
            sb.setLength(sb.length - 1)
        }
        return sb.toString()
    }

    /**
     * Splits a query into normalized non-blank tokens.
     */
    fun tokenize(rawQuery: String): List<String> {
        val norm = normalize(rawQuery)
        if (norm.isEmpty()) return emptyList()
        return norm.split(' ').filter { it.isNotEmpty() }
    }

    /**
     * Returns true when [candidate] matches [query] under case-insensitive, separator-agnostic
     * partial/token rules.
     */
    fun matchesPartial(candidate: String, query: String): Boolean {
        val rawLower = query.trim().lowercase(Locale.ROOT)
        if (rawLower.isEmpty()) return true
        val normQuery = normalize(rawLower)
        val tokens = if (normQuery.contains(' ')) normQuery.split(' ').filter { it.isNotEmpty() } else emptyList()
        val lower = candidate.lowercase(Locale.ROOT)
        if (lower.contains(rawLower)) return true
        val norm = normalize(candidate)
        if (normQuery.isNotEmpty() && norm.contains(normQuery)) return true
        return tokens.isNotEmpty() && tokens.all { tok -> lower.contains(tok) || norm.contains(tok) }
    }

    /**
     * Returns a relevance score (higher is better, 0 means no match) for ranking search results.
     */
    fun relevanceScore(candidate: String, query: String): Int {
        val rawLower = query.trim().lowercase(Locale.ROOT)
        if (rawLower.isEmpty()) return 0
        val lower = candidate.lowercase(Locale.ROOT)
        val normQuery = normalize(rawLower)
        val norm = normalize(candidate)
        return when {
            lower == rawLower -> 100
            normQuery.isNotEmpty() && norm == normQuery -> 95
            lower.startsWith(rawLower) -> 80
            normQuery.isNotEmpty() && norm.startsWith(normQuery) -> 75
            lower.contains(rawLower) -> 60
            normQuery.isNotEmpty() && norm.contains(normQuery) -> 55
            else -> {
                val tokens = tokenize(rawLower)
                if (tokens.isNotEmpty() && tokens.all { tok -> lower.contains(tok) || norm.contains(tok) }) 40 else 0
            }
        }
    }
}
