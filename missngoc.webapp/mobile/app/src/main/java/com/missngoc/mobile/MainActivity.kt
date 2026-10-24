package com.missngoc.mobile

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import com.missngoc.mobile.databinding.ActivityMainBinding

/** Single activity; every screen is a Fragment in nav_graph.xml. */
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
        navController = navHost.navController
        appBarConfiguration = AppBarConfiguration(
            setOf(R.id.loginFragment, R.id.changePasswordFragment, R.id.classListFragment)
        )
        setupActionBarWithNavController(navController, appBarConfiguration)

        val session = appContainer.session
        session.expired.observe(this) { expired ->
            if (!expired) return@observe
            session.handled()
            if (navController.currentDestination?.id != R.id.loginFragment) {
                Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show()
                navController.navigate(R.id.loginFragment, null, navOptions {
                    popUpTo(R.id.nav_graph) { inclusive = true }
                })
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
}
