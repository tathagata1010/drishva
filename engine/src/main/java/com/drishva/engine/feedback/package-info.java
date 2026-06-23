/**
 * feedback — the learning loop. After publish, compares prediction vs. reality and writes learning
 * back into {@code memory} (creator_facts confidence). The seam ships in V0 (predictions table);
 * the loop runs in V3. This is what turns an AI assistant into an AI learning system.
 */
package com.drishva.engine.feedback;
