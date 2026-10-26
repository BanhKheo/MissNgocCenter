package com.missngoc.mobile.ui.capture

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.missngoc.mobile.R
import com.missngoc.mobile.databinding.FragmentCaptureBinding

class CaptureFragment : Fragment() {
    private var _binding: FragmentCaptureBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CaptureViewModel by viewModels()

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        viewModel.onPhotoTaken(success)
    }
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        viewModel.onPhotoPicked(uri)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCaptureBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.takePhoto.setOnClickListener {
            try {
                takePicture.launch(viewModel.newCameraUri())
            } catch (e: ActivityNotFoundException) {
                Snackbar.make(binding.root, R.string.no_camera_app, Snackbar.LENGTH_LONG).show()
            }
        }
        binding.pickPhoto.setOnClickListener { pickImage.launch("image/*") }

        val adapter = PendingUploadAdapter(onRetry = viewModel::retry, onDelete = viewModel::discard)
        binding.uploads.layoutManager = GridLayoutManager(requireContext(), 2)
        binding.uploads.adapter = adapter

        var queued: Int? = null
        viewModel.uploads.observe(viewLifecycleOwner) { uploads ->
            adapter.submitList(uploads)
            binding.empty.isVisible = uploads.isEmpty()
            if (queued != null && uploads.size < queued!!) viewModel.refreshServerCount()
            queued = uploads.size
        }
        viewModel.serverImageCount.observe(viewLifecycleOwner) { count ->
            binding.serverCount.text = getString(R.string.server_image_count, count)
        }
        viewModel.saving.observe(viewLifecycleOwner) { saving ->
            binding.saving.isVisible = saving
            binding.takePhoto.isEnabled = !saving
            binding.pickPhoto.isEnabled = !saving
        }
        viewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { Snackbar.make(binding.root, it, Snackbar.LENGTH_SHORT).show() }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
