package com.missngoc.mobile.ui.login

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.missngoc.mobile.BuildConfig
import com.missngoc.mobile.R
import com.missngoc.mobile.databinding.FragmentLoginBinding

class LoginFragment : Fragment() {
    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!
    private val viewModel: LoginViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.serverAddress.text = getString(R.string.server_address, BuildConfig.API_BASE_URL)
        binding.loginButton.setOnClickListener { submit() }
        binding.password.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) submit()
            false
        }

        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            binding.progress.isVisible = loading
            binding.loginButton.isEnabled = !loading
        }
        viewModel.error.observe(viewLifecycleOwner) { message ->
            binding.error.text = message
            binding.error.isVisible = message != null
        }
        viewModel.destination.observe(viewLifecycleOwner) { event ->
            when (event.getContentIfNotHandled()) {
                LoginViewModel.Destination.CLASSES ->
                    findNavController().navigate(LoginFragmentDirections.actionLoginToClasses())
                LoginViewModel.Destination.CHANGE_PASSWORD ->
                    findNavController().navigate(LoginFragmentDirections.actionLoginToChangePassword())
                null -> Unit
            }
        }
    }

    private fun submit() {
        viewModel.login(binding.username.text.toString(), binding.password.text.toString())
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
