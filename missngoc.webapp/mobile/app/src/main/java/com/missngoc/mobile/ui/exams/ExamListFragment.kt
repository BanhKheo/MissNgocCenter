package com.missngoc.mobile.ui.exams

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import com.google.android.material.snackbar.Snackbar
import com.missngoc.mobile.R
import com.missngoc.mobile.databinding.FragmentListBinding

class ExamListFragment : Fragment() {
    private var _binding: FragmentListBinding? = null
    private val binding get() = _binding!!
    private val args: ExamListFragmentArgs by navArgs()
    private val viewModel: ExamListViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = ExamAdapter { exam ->
            if (exam.gradingMode == "MANUAL") {
                Snackbar.make(binding.root, R.string.manual_exam_on_web, Snackbar.LENGTH_SHORT).show()
            } else {
                findNavController().navigate(
                    ExamListFragmentDirections.actionExamsToStudents(exam.id, args.classId, exam.title)
                )
            }
        }
        binding.list.adapter = adapter
        binding.empty.setText(R.string.no_exams)
        binding.swipeRefresh.setOnRefreshListener { viewModel.refresh() }

        viewModel.exams.observe(viewLifecycleOwner) { exams ->
            adapter.submitList(exams)
            binding.empty.isVisible = exams.isEmpty()
        }
        viewModel.refreshing.observe(viewLifecycleOwner) { binding.swipeRefresh.isRefreshing = it }
        viewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG).show() }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
