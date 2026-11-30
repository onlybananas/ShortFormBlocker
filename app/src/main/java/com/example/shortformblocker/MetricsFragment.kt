package com.example.shortformblocker

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.Executors

// TODO: Rename parameter arguments, choose names that match
// the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"
private const val TAG = "MetricsFragment"

/**
 * A simple [Fragment] subclass.
 * Use the [MetricsFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class MetricsFragment : Fragment() {
    // TODO: Rename and change types of parameters
    private var param1: String? = null
    private var param2: String? = null

    // Background thread for reading usage stats, and a handler to post results back to the UI
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            param1 = it.getString(ARG_PARAM1)
            param2 = it.getString(ARG_PARAM2)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_metrics, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Open the system Usage access screen so the user can grant access
        view.findViewById<Button>(R.id.grantUsageAccessButton).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(
                    requireContext(),
                    "Usage access settings aren't available on this device",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-check every time, since the user may be returning from Settings
        val hasAccess = UsageStatsHelper.hasUsageAccess(requireContext())
        view?.findViewById<View>(R.id.usageAccessCard)?.visibility =
            if (hasAccess) View.GONE else View.VISIBLE

        if (hasAccess) loadWeeklyUsage()
    }

    override fun onDestroy() {
        super.onDestroy()
        // kill the background thread when the fragment's gone so it doesn't leak
        executor.shutdown()
    }

    // grabs usage for last week (sun-sat) and this week (sun-today) in the background
    private fun loadWeeklyUsage() {
        // use the app context in the background so its not holding onto the fragment/activity if the user leaves the page
        val appContext = requireContext().applicationContext

        // figure out which days to load. weeks start on sunday to match the SUN-SAT labels
        val today = LocalDate.now()
        val thisWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        val lastWeekStart = thisWeekStart.minusWeeks(1)

        // 14 days starting from last sunday, minus any days that haven't happened yet
        val days = (0L until 14L)
            .map { lastWeekStart.plusDays(it) }
            .filter { !it.isAfter(today) }

        // reading usage needs time to load, so keep it off the main (ui) thread
        executor.execute {
            val usage = UsageStatsHelper.usageForDays(appContext, days)

            // views can only be touched on the main thread, so hop back over to it
            mainHandler.post {
                // user might've left the page while this was loading
                if (!isAdded || view == null) return@post

                // temporary: logging until the chart is added (tag:MetricsFragment)
                usage.forEach { (day, apps) ->
                    val total = apps.values.sum() // total time across all tracked apps
                    Log.d(TAG, "$day: total=${UsageStatsHelper.formatDuration(total)} $apps")
                }
            }
        }
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment MetricsFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            MetricsFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }
}