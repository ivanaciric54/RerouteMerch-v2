package elfak.diplomski.reroutemerch

import android.os.Bundle
/*import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold*/
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.google.firebase.Firebase
import elfak.diplomski.reroutemerch.ui.theme.RerouteMerchTheme
import com.google.firebase.firestore.FirebaseFirestore
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.findNavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import elfak.diplomski.reroutemerch.databinding.ActivityMainBinding
import androidx.activity.addCallback
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.os.Build
import androidx.navigation.NavOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.ListenerRegistration


class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var bottomNav: BottomNavigationView
    private lateinit var db: FirebaseFirestore
    private var unreadListener: ListenerRegistration? = null


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.bottomNav.visibility = View.GONE
        db = FirebaseFirestore.getInstance()
        bottomNav = findViewById(R.id.bottomNav)

        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                Log.d("FCM", "TOKEN = $token")

                val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@addOnSuccessListener

                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(uid)
                    .update("fcmToken", token)
            }

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment_container) as NavHostFragment
        val navController = navHostFragment.navController

        val graph = navController.navInflater.inflate(R.navigation.my_nav_graph)

        onBackPressedDispatcher.addCallback(this) {

            when (navController.currentDestination?.id) {

                R.id.messagesFragment -> {

                    val entry = navController.currentBackStackEntry
                    val from = entry?.arguments?.getString("from")
                    val otherUserId = entry?.arguments?.getString("otherUserId")

                    when (from) {

                        "otherProfile" -> {
                            navController.navigate(
                                R.id.otherProfileFragment,
                                Bundle().apply {
                                    putString("otherUserId", otherUserId)
                                }
                            )
                        }

                        "chat" -> {
                            navController.navigate(R.id.chatFragment)
                        }

                        else -> {
                            navController.navigate(R.id.chatFragment)
                        }
                    }
                }

                R.id.editProfileFragment -> {
                    navController.navigate(
                        R.id.profileFragment,
                        null,
                        NavOptions.Builder()
                            .setLaunchSingleTop(true)
                            .setRestoreState(true)
                            .build()
                    )
                }
                R.id.otherProfileFragment -> {

                    val entry = navController.currentBackStackEntry
                    val from = entry?.arguments?.getString("from")

                    when (from) {

                        "home" -> {
                            navController.popBackStack(R.id.homeFragment, false)
                        }

                        "profile" -> {
                            navController.popBackStack(R.id.profileFragment, false)
                        }

                        else -> {
                            navController.popBackStack()
                        }
                    }
                }

                R.id.profileFragment,
                R.id.chatFragment,
                R.id.settingsFragment -> {
                    navController.popBackStack(R.id.homeFragment, false)
                }

                R.id.homeFragment -> {
                    finish()
                }

                else -> {
                    navController.popBackStack()
                }
            }
        }

        val user = FirebaseAuth.getInstance().currentUser

        graph.setStartDestination(
            if (user == null) {
                R.id.signInFragment
            } else {
                R.id.homeFragment
            }
        )

        navController.graph = graph

        //binding.bottomNav.setupWithNavController(navController)
        binding.bottomNav.setOnItemSelectedListener { item ->

            when (item.itemId) {

                R.id.homeFragment -> {
                    navController.navigate(
                        R.id.homeFragment,
                        null,
                        NavOptions.Builder()
                            .setLaunchSingleTop(true)
                            .setRestoreState(false)
                            .setPopUpTo(R.id.homeFragment, false)
                            .build()
                    )
                    true
                }

                R.id.chatFragment -> {
                    navController.navigate(
                        R.id.chatFragment,
                        null,
                        NavOptions.Builder()
                            .setLaunchSingleTop(true)
                            .setRestoreState(false)
                            .setPopUpTo(R.id.chatFragment, true)
                            .build()
                    )
                    true
                }

                R.id.profileFragment -> {
                    navController.navigate(
                        R.id.profileFragment,
                        null,
                        NavOptions.Builder()
                            .setLaunchSingleTop(true)
                            .setRestoreState(false)
                            .setPopUpTo(R.id.profileFragment, true)
                            .build()
                    )
                    true
                }

                R.id.settingsFragment -> {
                    navController.navigate(
                        R.id.settingsFragment,
                        null,
                        NavOptions.Builder()
                            .setLaunchSingleTop(true)
                            .setRestoreState(false)
                            .setPopUpTo(R.id.homeFragment, false)
                            .build()
                    )
                    true
                }

                else -> false
            }
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            when (destination.id) {
                R.id.signInFragment,
                R.id.registerFragment,
                R.id.register_detailsFragment,
                R.id.welcomeFragment -> {
                    binding.bottomNav.visibility = View.GONE
                }
                else -> {
                    binding.bottomNav.visibility = View.VISIBLE
                }
            }
        }

        // region chat notif
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    1001
                )
            }
        }
        // endregion

        if (FirebaseAuth.getInstance().currentUser != null) {
            listenForUnreadChats()
        }

        db.collection("users")
            .get()
            .addOnSuccessListener { result ->
                if (result.isEmpty) {
                    Log.d("Firestore", "nema korisnika u kolekciji")
                } else {
                    for (document in result) {
                        val email = document.getString("email") ?: "nema emaila"
                        Log.d("Firestore", " ID: ${document.id}, email: $email")
                    }
                }

            }
            .addOnFailureListener { e ->
                Log.e("Firestore", " greska pri citanju", e)
            }

    }

    private fun showChatBadge(show: Boolean) {
        val chatMenuId = R.id.chatFragment

        if (!binding.bottomNav.isShown) return

        if (show) {
            bottomNav.getOrCreateBadge(chatMenuId).apply {
                isVisible = true
                clearNumber()
            }
        } else {
            bottomNav.removeBadge(chatMenuId)
        }
    }


    private fun listenForUnreadChats() {

        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        unreadListener?.remove()

        unreadListener = db.collection("chats")
            .addSnapshotListener { chatSnapshot, error ->

                if (error != null || chatSnapshot == null) return@addSnapshotListener

                val chatIds = chatSnapshot.documents
                    .filter {
                        it.getString("user1") == myUid || it.getString("user2") == myUid
                    }
                    .map { it.id }

                if (chatIds.isEmpty()) return@addSnapshotListener

                for (chatId in chatIds) {

                    db.collection("chats")
                        .document(chatId)
                        .collection("messages")
                        .whereEqualTo("seen", false)
                        .get()
                        .addOnSuccessListener { snapshot ->

                            if (snapshot.documents.any {
                                    it.getString("senderId") != myUid
                                }) {
                                updateChatBadge(true)
                            }
                        }
                }
            }
    }

    private fun updateChatBadge(show: Boolean) {

        if (!show) return

        val chatMenuId = R.id.chatFragment

        if (!binding.bottomNav.isShown) return

        if (show) {
            val badge = bottomNav.getOrCreateBadge(chatMenuId)
            badge.isVisible = true
            badge.clearNumber()
        } else {
            bottomNav.removeBadge(chatMenuId)
        }
    }

    fun setChatBadge(show: Boolean) {
        showChatBadge(show)
    }

    override fun onDestroy() {
        super.onDestroy()
        unreadListener?.remove()
    }

}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    RerouteMerchTheme {
        Greeting("Android")
    }
}