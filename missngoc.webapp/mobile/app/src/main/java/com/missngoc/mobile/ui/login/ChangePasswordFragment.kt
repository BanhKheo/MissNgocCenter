package com.missngoc.mobile.ui.login

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.missngoc.mobile.R
import com.missngoc.mobile.databinding.FragmentChangePasswordBinding

class ChangePasswordFragment : Fragment() {
    private var _binding: FragmentChangePasswordBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ChangePasswordViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentChangePasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.saveButton.setOnClickListener {
            viewModel.save(
                binding.currentPassword.text.toString(),
                binding.newPassword.text.toString(),
                binding.confirmPassword.text.toString(),
            )
        }
        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.progress.isVisible = loading
            binding.saveButton.isEnabled = !loading
        }
        viewModel.error.observe(viewLifecycleOwner) { message ->
            binding.error.text = message
            binding.error.isVisible = message != null
        }
        viewModel.done.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let {
                Toast.makeText(requireContext(), R.string.password_changed, Toast.LENGTH_SHORT).show()
                findNavController().navigate(ChangePasswordFragmentDirections.actionChangePasswordToClasses())
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
