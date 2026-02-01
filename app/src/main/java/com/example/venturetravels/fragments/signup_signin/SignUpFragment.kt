package com.example.venturetravels.fragments.signup_signin

import android.os.Bundle
import android.text.TextUtils
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.AppCompatButton
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.venturetravels.R
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import java.util.Locale

class SignUpFragment : Fragment() {

    // Firebase
    private lateinit var auth: FirebaseAuth
    private lateinit var googleClient: GoogleSignInClient

    // Views (IDs from fragment_sign_up.xml)
    private lateinit var btnBack: ImageButton
    private lateinit var btnGoogle: ImageButton
    private lateinit var btnGitHub: ImageButton
    private lateinit var btnSignUp: AppCompatButton // id is btnSignIn in XML, label is "Sign Up"
    private lateinit var etFullName: EditText
    private lateinit var etUsername: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var etConfirmPassword: EditText

    // Google sign-in launcher
    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val credential = GoogleAuthProvider.getCredential(account.idToken, null)
            setUiEnabled(false)
            auth.signInWithCredential(credential)
                .addOnCompleteListener { signInTask ->
                    setUiEnabled(true)
                    if (signInTask.isSuccessful) {
                        val isNew = signInTask.result?.additionalUserInfo?.isNewUser == true
                        toast(if (isNew) "Account created with Google" else "Signed in with Google")
                        if (isNew) goToOnboarding() else goHome()
                    } else {
                        toast(signInTask.exception?.localizedMessage ?: "Google sign in failed")
                    }
                }
        } catch (e: Exception) {
            toast(e.localizedMessage ?: "Google sign in canceled")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()

        // NOTE: default_web_client_id comes from google-services.json
        val webClientId = getString(R.string.default_web_client_id)
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
        googleClient = GoogleSignIn.getClient(requireContext(), gso)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_sign_up, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Bind views
        btnBack           = view.findViewById(R.id.btnBack)
        btnGoogle         = view.findViewById(R.id.btnGoogle)
        btnGitHub         = view.findViewById(R.id.btnGitHub)
        btnSignUp         = view.findViewById(R.id.btnSignIn) // XML id is btnSignIn, text is "Sign Up"
        etFullName        = view.findViewById(R.id.FullName)
        etUsername        = view.findViewById(R.id.Username)
        etEmail           = view.findViewById(R.id.Email)
        etPassword        = view.findViewById(R.id.Password)
        etConfirmPassword = view.findViewById(R.id.ConfirmPassword)

        btnBack.setOnClickListener {
            activity?.onBackPressedDispatcher?.onBackPressed()
        }

        // Email/Password Sign Up → always new → go to onboarding
        btnSignUp.setOnClickListener {
            val fullName = etFullName.text?.toString()?.trim().orEmpty()
            val username = etUsername.text?.toString()?.trim().orEmpty()
            val email    = etEmail.text?.toString()?.trim().orEmpty()
            val pass     = etPassword.text?.toString()?.trim().orEmpty()
            val confirm  = etConfirmPassword.text?.toString()?.trim().orEmpty()

            if (!isValidEmail(email)) {
                toast("Please enter a valid email address.")
                return@setOnClickListener
            }
            if (pass.length < 6) {
                toast("Password must be at least 6 characters.")
                return@setOnClickListener
            }
            if (pass != confirm) {
                toast("Passwords do not match.")
                return@setOnClickListener
            }

            setUiEnabled(false)
            auth.createUserWithEmailAndPassword(email, pass)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        // Choose display name
                        val display = when {
                            fullName.isNotBlank() -> fullName
                            username.isNotBlank() -> username
                            else -> email.substringBefore('@').replaceFirstChar {
                                it.titlecase(Locale.getDefault())
                            }
                        }
                        val updates = UserProfileChangeRequest.Builder()
                            .setDisplayName(display)
                            .build()
                        auth.currentUser?.updateProfile(updates)?.addOnCompleteListener {
                            setUiEnabled(true)
                            toast("Account created")
                            goToOnboarding()
                        } ?: run {
                            setUiEnabled(true)
                            goToOnboarding()
                        }
                    } else {
                        setUiEnabled(true)
                        toast(task.exception?.localizedMessage ?: "Sign up failed")
                    }
                }
        }

        // Google (creates account if first time, else sign in)
        btnGoogle.setOnClickListener {
            googleClient.signOut().addOnCompleteListener {
                googleSignInLauncher.launch(googleClient.signInIntent)
            }
        }

        // GitHub (creates account if first time, else sign in)
        btnGitHub.setOnClickListener { signInWithGitHub() }
    }

    // --- GitHub OAuth via Firebase ---
    private fun signInWithGitHub() {
        val pending = auth.pendingAuthResult
        if (pending != null) {
            setUiEnabled(false)
            pending.addOnCompleteListener { task ->
                setUiEnabled(true)
                if (task.isSuccessful) {
                    val isNew = task.result?.additionalUserInfo?.isNewUser == true
                    toast(if (isNew) "Account created with GitHub" else "Signed in with GitHub")
                    if (isNew) goToOnboarding() else goHome()
                } else {
                    toast(task.exception?.localizedMessage ?: "GitHub sign in failed")
                }
            }
            return
        }

        val provider = OAuthProvider.newBuilder("github.com").apply {
            addCustomParameter("allow_signup", "true")
            scopes = listOf("user:email")
        }

        setUiEnabled(false)
        auth.startActivityForSignInWithProvider(requireActivity(), provider.build())
            .addOnCompleteListener { task ->
                setUiEnabled(true)
                if (task.isSuccessful) {
                    val isNew = task.result?.additionalUserInfo?.isNewUser == true
                    toast(if (isNew) "Account created with GitHub" else "Signed in with GitHub")
                    if (isNew) goToOnboarding() else goHome()
                } else {
                    toast(task.exception?.localizedMessage ?: "GitHub sign in failed")
                }
            }
    }

    // --- Helpers ---
    private fun isValidEmail(email: String): Boolean =
        !TextUtils.isEmpty(email) && Patterns.EMAIL_ADDRESS.matcher(email).matches()

    private fun setUiEnabled(enabled: Boolean) {
        btnBack.isEnabled = enabled
        btnGoogle.isEnabled = enabled
        btnGitHub.isEnabled = enabled
        btnSignUp.isEnabled = enabled
        etFullName.isEnabled = enabled
        etUsername.isEnabled = enabled
        etEmail.isEnabled = enabled
        etPassword.isEnabled = enabled
        etConfirmPassword.isEnabled = enabled
    }

    private fun toast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()

    private fun goHome() {
        // For existing users signing in through this screen (Google/GitHub returning users)
        findNavController().navigate(R.id.action_signUpFragment_to_nav_home)
    }

    private fun goToOnboarding() {
        // For NEWLY created users -> onboarding page 1
        // Ensure this action/destination exists in your nav_graph
        findNavController().navigate(R.id.action_signUpFragment_to_onboardingPage1Fragment)
        // (Alternatively: findNavController().navigate(R.id.onboardingPage1Fragment))
    }
}
