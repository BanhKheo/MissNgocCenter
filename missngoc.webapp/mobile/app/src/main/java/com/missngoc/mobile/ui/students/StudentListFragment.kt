package com.missngoc.mobile.ui.students

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.core.view.MenuProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.google.android.material.snackbar.Snackbar
import com.missngoc.mobile.R
import com.missngoc.mobile.databinding.FragmentListBinding

class StudentListFragment : Fragment() {
    private var _binding: FragmentListBinding? = null
    private val binding get() = _binding!!
    private val args: StudentListFragmentArgs by navArgs()
    private val viewModel: StudentListViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = StudentAdapter { student ->
            findNavController().navigate(
                StudentListFragmentDirections.actionStudentsToCapture(
                    args.examId, student.studentId, student.fullName, student.imageCount
                )
            )
        }
        binding.list.adapter = adapter
        binding.empty.setText(R.string.no_students)
        binding.swipeRefresh.setOnRefreshListener { viewModel.refresh() }

        viewModel.items.observe(viewLifecycleOwner) { items ->
            adapter.submitList(items)
            binding.empty.isVisible = items.isEmpty()
        }
        viewModel.refreshing.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
        viewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG).show() }
        }

        requireActivity().addMenuProvider(object : MenuProvider {
            override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                menuInflater.inflate(R.menu.menu_students, menu)
            }

            override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                if (menuItem.itemId != R.id.action_results) return false
                findNavController().navigate(
                    StudentListFragmentDirections.actionStudentsToResults(args.examId, args.examTitle)
                )
                return true
            }
        }, viewLifecycleOwner, Lifecycle.State.RESUMED)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh() // statuses change after uploads and grading
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
