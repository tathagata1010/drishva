/**
 * memory — the long-term moat store: structured {@code creator_facts}, embeddings, summaries,
 * profile snapshots, the topic/theme taxonomy, and the creator knowledge graph. Profile-building
 * lives here. Rule: modules talk through service interfaces, never reaching into each other's tables.
 */
package com.drishva.engine.memory;
