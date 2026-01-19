package elfak.diplomski.reroutemerch

import android.app.AlertDialog
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.widget.Toast
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import elfak.diplomski.reroutemerch.databinding.FragmentSettingsBinding
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.EmailAuthProvider
import android.widget.EditText



// TODO: Rename parameter arguments, choose names that match
// the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

/**
 * A simple [Fragment] subclass.
 * Use the [SettingsFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class SettingsFragment : Fragment() {
    // TODO: Rename and change types of parameters
    private var param1: String? = null
    private var param2: String? = null
    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth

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

        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        auth = FirebaseAuth.getInstance()

        binding.tvSignOut.setOnClickListener {
            auth.signOut()

            findNavController().navigate(R.id.action_settingsFragment_to_signInFragment)
        }

        binding.tvDeleteAccount.setOnClickListener {

            val dialogView = layoutInflater.inflate(R.layout.delete_account_warning, null)

            val dialog = AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(true)
                .create()

            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            dialog.show()

            dialogView.findViewById<View>(R.id.delete_account_warning_check).setOnClickListener {
                dialog.dismiss()

                val user = auth
                val uid = auth.currentUser?.uid

                if (uid != null) {
                    showPasswordDialog(user, uid)
                } else {
                    Toast.makeText(requireContext(), "User not logged in.", Toast.LENGTH_SHORT).show()
                }
            }

            dialogView.findViewById<View>(R.id.delete_account_warning_cancel).setOnClickListener {
                dialog.dismiss()
            }
        }

        return binding.root
    }

    private fun showPasswordDialog(user: FirebaseAuth, uid: String) {
        val dialogView = layoutInflater.inflate(R.layout.enter_password_dialog, null)
        val passwordInput = dialogView.findViewById<EditText>(R.id.enter_password_dialog_password)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()

        // potvrda lozinke
        dialogView.findViewById<View>(R.id.enter_password_confirm).setOnClickListener {
            val password = passwordInput.text.toString().trim()

            if (password.isEmpty()) {
                Toast.makeText(requireContext(), "Password is required.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val email = user.currentUser?.email
            if (email == null) {
                Toast.makeText(requireContext(), "Missing email.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val credential = EmailAuthProvider.getCredential(email, password)

            //  reauthentification
            user.currentUser!!.reauthenticate(credential)
                .addOnSuccessListener {
                    dialog.dismiss()
                    deleteAccountConfirmed(user, uid)
                }
                .addOnFailureListener {
                    Toast.makeText(requireContext(), "Wrong password.", Toast.LENGTH_LONG).show()
                }
        }
    }


    private fun deleteAccountConfirmed(auth: FirebaseAuth, uid: String) {
        val db = FirebaseFirestore.getInstance()

        val batch = db.batch()

        val userRef = db.collection("users").document(uid)
        val publicRef = db.collection("publicUsers").document(uid)

        batch.delete(userRef)
        batch.delete(publicRef)

        batch.commit()
            .addOnSuccessListener {

                auth.currentUser!!.delete()
                    .addOnSuccessListener {
                        auth.signOut()
                        findNavController().navigate(R.id.signInFragment)
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(
                            requireContext(),
                            "Error deleting auth user: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    requireContext(),
                    "Error deleting Firestore data: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }



    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment SettingsFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            SettingsFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }
}