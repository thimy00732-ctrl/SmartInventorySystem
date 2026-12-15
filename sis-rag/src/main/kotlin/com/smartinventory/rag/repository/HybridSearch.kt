package com.smartinventory.rag.repository

import com.smartinventory.rag.llm.RetrievedChunk

internal object HybridSearch {
    fun reciprocalRankFusion(
        semantic: List<RetrievedChunk>,
        keyword: List<RetrievedChunk>,
        limit: Int,
        rankConstant: Int = 60
    ): List<RetrievedChunk> {
        require(limit > 0) { "limit phải lớn hơn 0" }
        require(rankConstant > 0) { "rankConstant phải lớn hơn 0" }

        val scores = mutableMapOf<Long, Double>()
        val chunks = mutableMapOf<Long, RetrievedChunk>()

        fun addRanks(results: List<RetrievedChunk>) {
            results.forEachIndexed { index, chunk ->
                val rank = index + 1
                scores.merge(chunk.chunkId, 1.0 / (rankConstant + rank), Double::plus)
                chunks.putIfAbsent(chunk.chunkId, chunk)
            }
        }

        addRanks(semantic)
        addRanks(keyword)

        return scores.keys
            .sortedWith(
                compareByDescending<Long> { scores.getValue(it) }
                    .thenBy { it }
            )
            .take(limit)
            .mapNotNull(chunks::get)
    }
}
