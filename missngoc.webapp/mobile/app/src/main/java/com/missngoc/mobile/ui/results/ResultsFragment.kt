package com.missngoc.mobile.ui.results

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.missngoc.mobile.R
import com.missngoc.mobile.data.remote.GradingRunDto
import com.missngoc.mobile.data.remote.SubmissionRowDto
import com.missngoc.mobile.databinding.FragmentResultsBinding
import com.missngoc.mobile.ui.students.StudentAdapter
import com.missngoc.mobile.util.formatScore

class ResultsFragment : Fragment() {
    private var _binding: FragmentResultsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ResultsViewModel by viewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentResultsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = StudentAdapter(onClick = null)
        binding.list.adapter = adapter

        binding.gradeNew.setOnClickListener { viewModel.startGrading(regrade = false) }
        binding.regradeAll.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.regrade_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.regrade_all) { _, _ -> viewModel.startGrading(regrade = true) }
                .show()
        }

        viewModel.run.observe(viewLifecycleOwner) { run ->
            showRun(run)
            updateButtons()
        }
        viewModel.busy.observe(viewLifecycleOwner) { updateButtons() }
        viewModel.rows.observe(viewLifecycleOwner) { rows ->
            adapter.submitList(rows.map { it.toItem() })
            binding.summary.text = summary(rows)
        }
        viewModel.message.observe(viewLifecycleOwner) { event ->
            event.getContentIfNotHandled()?.let { Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG).show() }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun showRun(run: GradingRunDto?) {
        val running = run != null && !run.finished
        binding.runStatus.text = when {
            run == null -> getString(R.string.no_run_yet)
            running -> getString(R.string.run_progress, run.done, run.total)
            else -> getString(R.string.run_finished, run.done, run.total)
        }
        binding.runProgress.isVisible = running
        if (run != null && run.total > 0) {
            binding.runProgress.setProgressCompat(run.done * 100 / run.total, true)
        }
    }

    private fun updateButtons() {
        val run = viewModel.run.value
        val enabled = viewModel.busy.value != true && (run == null || run.finished)
        binding.gradeNew.isEnabled = enabled
        binding.regradeAll.isEnabled = enabled
    }

    private fun summary(rows: List<SubmissionRowDto>): String {
        val graded = rows.count { it.status == "GRADED" }
        val needsReview = rows.count { it.status == "NEEDS_REVIEW" }
        val scores = rows.mapNotNull { it.score }
        val average = if (scores.isEmpty()) "–" else formatScore(scores.average())
        return getString(R.string.results_summary, graded, needsReview, average)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
