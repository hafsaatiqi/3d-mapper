package com.example.nodemapper3d.models

import com.google.gson.Gson

data class Node(
    val id: String,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var label: String = ""
)

data class Anchor(
    val anchorId: String,
    val nodeId: String
)

data class FloorMap(
    val nodes: Map<String, Node> = emptyMap(),
    val edges: List<String> = emptyList(),
    val anchors: Map<String, Anchor> = emptyMap()
) {
    fun toJson(): String {
        // Convert to export format
        val exportNodes = nodes.mapValues { (_, node) ->
            ExportNode(node.x, node.y, node.z, node.label)
        }
        val exportAnchors = anchors.mapValues { (_, anchor) ->
            ExportAnchor(anchor.nodeId)
        }

        val exportData = ExportData(
            nodes = exportNodes,
            edges = emptyList(),
            anchors = exportAnchors
        )

        return Gson().toJson(exportData)
    }
}

// For JSON export
private data class ExportNode(
    val x: Float,
    val y: Float,
    val z: Float,
    val label: String
)

private data class ExportAnchor(
    val node: String
)

private data class ExportData(
    val nodes: Map<String, ExportNode>,
    val edges: List<String>,
    val anchors: Map<String, ExportAnchor>
)