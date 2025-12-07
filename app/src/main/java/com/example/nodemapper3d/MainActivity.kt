package com.example.nodemapper3d

import android.Manifest
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.text.InputType
import android.util.Log
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.nodemapper3d.databinding.ActivityMainBinding
import com.example.nodemapper3d.models.Anchor
import com.example.nodemapper3d.models.FloorMap
import com.example.nodemapper3d.models.Node
import com.example.nodemapper3d.utils.CameraHelper
import com.example.nodemapper3d.utils.PositionTracker
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var cameraHelper: CameraHelper
    private lateinit var positionTracker: PositionTracker

    private val nodes = mutableMapOf<String, Node>()
    private val anchors = mutableMapOf<String, Anchor>()
    private var nodeCounter = 1

    companion object {
        private const val PERMISSION_REQUEST_CAMERA = 100
        private const val PERMISSION_REQUEST_STORAGE = 101
        private const val TAG = "MainActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Initialize helpers
        cameraHelper = CameraHelper(this, this)
        positionTracker = PositionTracker(this)

        // Setup UI
        setupUI()

        // Check and request permissions
        checkPermissions()
    }

    private fun setupUI() {
        // Add Node Button
        binding.fabAddNode.setOnClickListener {
            showAddNodeDialog()
        }

        // Add Anchor Button
        binding.fabAddAnchor.setOnClickListener {
            if (nodes.isEmpty()) {
                showToast("Add at least one node first")
                return@setOnClickListener
            }
            showAddAnchorDialog()
        }

        // Export JSON Button
        binding.fabExport.setOnClickListener {
            if (nodes.isEmpty()) {
                showToast("No nodes to export")
                return@setOnClickListener
            }
            exportToJson()
        }

        // Reset Button
        binding.fabReset.setOnClickListener {
            positionTracker.resetPosition()
            updateStatus("Position reset to (0, 0, 0)")
            showToast("Position reset")
        }
    }

    private fun showAddNodeDialog() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Add Node")

        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_TEXT
        input.hint = "Enter node label"
        builder.setView(input)

        builder.setPositiveButton("OK") { dialog, which ->
            val label = input.text.toString().trim()
            if (label.isNotEmpty()) {
                addNode(label)
            } else {
                showToast("Label cannot be empty")
            }
        }

        builder.setNegativeButton("Cancel") { dialog, which ->
            dialog.cancel()
        }

        builder.show()
    }

    private fun addNode(label: String) {
        val nodeId = "N$nodeCounter"
        val position = positionTracker.getCurrentPosition()

        val node = Node(
            id = nodeId,
            x = position.first,
            y = position.second,
            z = position.third,
            label = label
        )

        nodes[nodeId] = node
        nodeCounter++

        updateStatus("Node added: $label at (${"%.2f".format(position.first)}, ${"%.2f".format(position.second)}, ${"%.2f".format(position.third)})")
        showToast("Node $nodeId added: $label")
    }

    private fun showAddAnchorDialog() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Add Anchor")

        val input = EditText(this)
        input.inputType = InputType.TYPE_CLASS_TEXT
        input.hint = "Enter anchor ID (e.g., QR1)"
        builder.setView(input)

        builder.setPositiveButton("Next") { dialog, which ->
            val anchorId = input.text.toString().trim()
            if (anchorId.isNotEmpty()) {
                showNodeSelectionDialog(anchorId)
            } else {
                showToast("Anchor ID cannot be empty")
            }
        }

        builder.setNegativeButton("Cancel") { dialog, which ->
            dialog.cancel()
        }

        builder.show()
    }

    private fun showNodeSelectionDialog(anchorId: String) {
        val nodeIds = nodes.keys.toTypedArray()

        val builder = AlertDialog.Builder(this)
        builder.setTitle("Select Node for $anchorId")

        builder.setItems(nodeIds) { dialog, which ->
            val selectedNodeId = nodeIds[which]
            anchors[anchorId] = Anchor(anchorId, selectedNodeId)

            updateStatus("Anchor $anchorId linked to $selectedNodeId")
            showToast("Anchor $anchorId linked to $selectedNodeId")
        }

        builder.setNegativeButton("Cancel") { dialog, which ->
            dialog.cancel()
        }

        builder.show()
    }

    private fun exportToJson() {
        // Create floor map with current data
        val floorMap = FloorMap(nodes.toMap(), emptyList(), anchors.toMap())
        val jsonString = floorMap.toJson()

        // Save to Downloads folder
        val fileName = "floor_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.json"

        try {
            val downloadsDir: File = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "NodeMapper3D")
            } else {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            }

            // Create directory if it doesn't exist
            if (!downloadsDir.exists()) {
                downloadsDir.mkdirs()
            }

            val file = File(downloadsDir, fileName)

            FileOutputStream(file).use { outputStream ->
                outputStream.write(jsonString.toByteArray())
            }

            updateStatus("Exported to: ${file.absolutePath}")
            showToast("JSON exported: $fileName")

        } catch (e: Exception) {
            showToast("Failed to export: ${e.message}")
            Log.e(TAG, "Export failed", e)
        }
    }

    private fun updateStatus(text: String) {
        binding.tvStatus.text = text
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun checkPermissions() {
        val permissionsNeeded = mutableListOf<String>()

        // Camera permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED) {
            permissionsNeeded.add(Manifest.permission.CAMERA)
        }

        // Storage permissions
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        if (permissionsNeeded.isNotEmpty()) {
            ActivityCompat.requestPermissions(
                this,
                permissionsNeeded.toTypedArray(),
                PERMISSION_REQUEST_CAMERA
            )
        } else {
            startCameraAndTracking()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        when (requestCode) {
            PERMISSION_REQUEST_CAMERA -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    startCameraAndTracking()
                } else {
                    showToast("Camera permission required")
                }
            }
        }
    }

    private fun startCameraAndTracking() {
        // Start camera
        cameraHelper.startCamera(binding.cameraPreview)

        // Start position tracking
        positionTracker.startTracking()
        updateStatus("Ready - Tracking position...")
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraHelper.shutdown()
        positionTracker.stopTracking()
    }
}