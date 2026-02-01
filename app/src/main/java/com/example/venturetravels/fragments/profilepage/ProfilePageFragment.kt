package com.example.venturetravels.fragments.profilepage

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.util.Base64
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.venturetravels.BuildConfig
import com.example.venturetravels.MainActivity
import com.example.venturetravels.R
import com.example.venturetravels.i18n.LanguageManager
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ProfilePageFragment : Fragment() {

    // Views
    private lateinit var ivPhoto: ImageView
    private lateinit var tvName: TextView
    private lateinit var tvUsername: TextView
    private lateinit var btnEdit: Button
    private lateinit var etName: EditText
    private lateinit var etSurname: EditText
    private lateinit var etEmail: EditText
    private lateinit var etDob: EditText
    private lateinit var etPhone: EditText
    private lateinit var etPasswordStub: EditText
    private lateinit var spLanguage: Spinner
    private lateinit var spNotifications: Spinner
    private lateinit var spCurrency: Spinner
    private lateinit var spWeather: Spinner
    private lateinit var tvLogout: TextView
    private lateinit var tvHelp: TextView
    private lateinit var progress: ProgressBar

    // State
    private var isEditing = false
    private var cameraTempUri: Uri? = null

    // Language spinner data
    private lateinit var languageLabels: Array<String>
    private lateinit var languageTags: Array<String>
    private var suppressLanguageCallback = false
    private var currentLanguageTag: String = ""

    // Firebase
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }

    // Biometric
    private lateinit var biometricPrompt: BiometricPrompt
    private lateinit var promptInfo: BiometricPrompt.PromptInfo

    // Gallery picker
    private val pickFromGallery = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> uri?.let { handlePickedImage(it) } }

    // Camera (with FileProvider)
    private val takePicture = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            cameraTempUri?.let { handlePickedImage(it) }
        } else {
            toast(getString(R.string.cancel))
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_profile_page, container, false)

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        super.onViewCreated(v, savedInstanceState)
        bindViews(v)
        initLanguageArrays()
        setAdapters()
        setupBiometricPrompt()
        setListeners()
        loadProfile()
    }

    private fun bindViews(v: View) {
        ivPhoto = v.findViewById(R.id.profile_image)
        tvName = v.findViewById(R.id.profile_name)
        tvUsername = v.findViewById(R.id.profile_username)
        btnEdit = v.findViewById(R.id.btn_edit_profile)
        etName = v.findViewById(R.id.input_name)
        etSurname = v.findViewById(R.id.input_surname)
        etEmail = v.findViewById(R.id.input_email)
        etDob = v.findViewById(R.id.input_date_of_birth)
        etPhone = v.findViewById(R.id.input_phone_number)
        etPasswordStub = v.findViewById(R.id.input_change_password)
        spLanguage = v.findViewById(R.id.spinner_language)
        spNotifications = v.findViewById(R.id.spinner_notifications)
        spCurrency = v.findViewById(R.id.spinner_currency)
        spWeather = v.findViewById(R.id.spinner_weather_units)
        tvLogout = v.findViewById(R.id.logout)
        tvHelp = v.findViewById(R.id.help)

        progress = ProgressBar(requireContext()).apply {
            isIndeterminate = true
            isVisible = false
        }
        (v as ViewGroup).addView(progress)

        setEditing(false)
    }

    private fun initLanguageArrays() {
        languageLabels = resources.getStringArray(R.array.language_labels)
        languageTags = resources.getStringArray(R.array.language_tags)
    }

    private fun setAdapters() {
        val langAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_dropdown_item,
            languageLabels
        )
        spLanguage.adapter = langAdapter

        fun Spinner.attach(opts: List<String>) {
            adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                opts
            )
        }

        spNotifications.attach(listOf("All", "Important only", "None"))
        spCurrency.attach(listOf("ZAR", "USD", "EUR", "GBP"))
        spWeather.attach(listOf("Metric (°C)", "Imperial (°F)"))
    }

    private fun setupBiometricPrompt() {
        val executor = ContextCompat.getMainExecutor(requireContext())

        biometricPrompt = BiometricPrompt(
            this, executor,
            object : BiometricPrompt.AuthenticationCallback() {

                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    // Authentication successful, enable editing mode
                    setEditing(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    // Handle errors (user cancelled, too many attempts, etc.)
                    when (errorCode) {
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_USER_CANCELED -> {
                            toast("Authentication cancelled")
                        }
                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> {
                            toast("Too many attempts. Try again later.")
                        }
                        else -> {
                            toast("Authentication error: $errString")
                        }
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    // This is called when biometric is valid but not recognized
                    toast("Biometric not recognized. Try again.")
                }
            })

        // Build the prompt info
        promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Verify Your Identity")
            .setSubtitle("Authenticate to edit your profile")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG
                        or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
    }

    private fun setListeners() {
        btnEdit.setOnClickListener {
            if (!isEditing) {
                // Require biometric authentication before allowing edit mode
                checkBiometricAvailabilityAndAuthenticate()
            } else {
                saveProfile()
            }
        }

        etPasswordStub.apply {
            isFocusable = false
            isClickable = true
            setOnClickListener {
                showChangePasswordDialog()
            }
        }

        ivPhoto.setOnClickListener { showPhotoChooser() }

        tvLogout.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.logout))
                .setMessage("Sign out and return to the login screen?")
                .setPositiveButton(getString(R.string.yes)) { _, _ ->
                    // Sign out from Firebase
                    auth.signOut()

                    // Clear biometric settings
                    val prefs = requireContext().getSharedPreferences("biometric_prefs", Context.MODE_PRIVATE)
                    prefs.edit().apply {
                        putBoolean("biometric_enabled", false)
                        remove("saved_email")
                        apply()
                    }

                    val ctx = requireActivity()
                    val intent = Intent(ctx, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                }
                .setNegativeButton(getString(R.string.cancel), null)
                .show()
        }

        tvHelp.setOnClickListener {
            toast("Help center coming soon.")
        }

        spLanguage.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (suppressLanguageCallback) return
                currentLanguageTag = languageTags.getOrNull(position) ?: ""
            }

            override fun onNothingSelected(parent: AdapterView<*>) {}
        }
    }

    private fun setEditing(enabled: Boolean) {
        isEditing = enabled
        btnEdit.text = if (enabled) getString(R.string.save) else getString(R.string.edit)
        listOf(etName, etSurname, etDob, etPhone).forEach { it.isEnabled = enabled }
        etEmail.isEnabled = false
        listOf(spLanguage, spNotifications, spCurrency, spWeather)
            .forEach { it.isEnabled = enabled }
    }

    private fun checkBiometricAvailabilityAndAuthenticate() {
        val biometricManager = BiometricManager.from(requireContext())
        val canAuthenticate = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG
                    or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )

        when (canAuthenticate) {
            BiometricManager.BIOMETRIC_SUCCESS -> {
                // Device supports biometrics and they're enrolled
                biometricPrompt.authenticate(promptInfo)
            }
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> {
                toast("No biometric hardware available on this device")
                showFallbackOption()
            }
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> {
                toast("Biometric hardware is currently unavailable")
                showFallbackOption()
            }
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                toast("No biometrics enrolled. Please set up biometrics in Settings.")
                showEnrollmentPrompt()
            }
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> {
                toast("Security update required for biometric authentication")
            }
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> {
                toast("Biometric authentication is not supported")
                showFallbackOption()
            }
            BiometricManager.BIOMETRIC_STATUS_UNKNOWN -> {
                toast("Biometric status unknown")
                showFallbackOption()
            }
        }
    }

    private fun showEnrollmentPrompt() {
        AlertDialog.Builder(requireContext())
            .setTitle("Biometric Setup Required")
            .setMessage("Would you like to set up biometric authentication in your device settings?")
            .setPositiveButton("Go to Settings") { _, _ ->

                try {
                    val enrollIntent = Intent(android.provider.Settings.ACTION_BIOMETRIC_ENROLL).apply {
                        putExtra(
                            android.provider.Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                            BiometricManager.Authenticators.BIOMETRIC_STRONG
                                    or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                        )
                    }
                    startActivity(enrollIntent)
                } catch (e: Exception) {
                    // Fallback to security settings
                    startActivity(Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS))
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showFallbackOption() {
        AlertDialog.Builder(requireContext())
            .setTitle("Biometric Unavailable")
            .setMessage("Biometric authentication is not available. Edit profile without biometrics?")
            .setPositiveButton("Continue") { _, _ ->
                setEditing(true)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // ---------------- Load & Save profile ----------------

    private fun loadProfile() {
        val user = auth.currentUser ?: return
        progress.isVisible = true

        val email = user.email.orEmpty()
        etEmail.setText(email)
        tvUsername.text = "@${email.substringBefore('@')}"

        db.collection("users").document(user.uid)
            .get()
            .addOnSuccessListener { d ->
                if (!isAdded) {
                    progress.isVisible = false
                    return@addOnSuccessListener
                }

                val name = d.getString("firstName").orEmpty()
                val surname = d.getString("lastName").orEmpty()
                val dob = d.getString("dob").orEmpty()
                val phone = d.getString("phone").orEmpty()

                val storedTag = d.getString("languageTag")
                    ?: d.getString("language")
                    ?: ""
                currentLanguageTag = storedTag

                val notifications = d.getString("notifications") ?: "All"
                val currency = d.getString("currency") ?: "ZAR"
                val weatherUnits = d.getString("weatherUnits") ?: "Metric (°C)"

                etName.setText(name)
                etSurname.setText(surname)
                etDob.setText(dob)
                etPhone.setText(phone)
                tvName.text = listOf(name, surname)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { "John Doe" }

                suppressLanguageCallback = true
                spLanguage.setSelection(indexOfLanguageTag(currentLanguageTag))
                suppressLanguageCallback = false

                spNotifications.setSelection(indexOf(spNotifications, notifications))
                spCurrency.setSelection(indexOf(spCurrency, currency))
                spWeather.setSelection(indexOf(spWeather, weatherUnits))

                val b64 = d.getString("photoBase64")
                val mime = d.getString("photoMime") ?: "image/jpeg"
                if (!b64.isNullOrBlank()) {
                    val dataUrl = "data:$mime;base64,$b64"
                    if (isAdded) {
                        Glide.with(this@ProfilePageFragment)
                            .load(dataUrl)
                            .centerCrop()
                            .into(ivPhoto)
                    }
                } else {
                    ivPhoto.setImageResource(R.drawable.deafult_profile_icon)
                }

                progress.isVisible = false
            }
            .addOnFailureListener {
                if (isAdded) {
                    progress.isVisible = false
                    toast("Failed to load profile")
                }
            }
    }

    private fun saveProfile() {
        val user = auth.currentUser ?: return
        progress.isVisible = true

        val data = mapOf(
            "firstName" to etName.text.toString().trim(),
            "lastName" to etSurname.text.toString().trim(),
            "dob" to etDob.text.toString().trim(),
            "phone" to etPhone.text.toString().trim(),
            "languageLabel" to spLanguage.selectedItem.toString(),
            "languageTag" to currentLanguageTag,
            "notifications" to spNotifications.selectedItem.toString(),
            "currency" to spCurrency.selectedItem.toString(),
            "weatherUnits" to spWeather.selectedItem.toString(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        db.collection("users").document(user.uid)
            .set(data, SetOptions.merge())
            .addOnSuccessListener {
                if (!isAdded) {
                    progress.isVisible = false
                    return@addOnSuccessListener
                }

                progress.isVisible = false
                setEditing(false)
                tvName.text = listOf(etName.text, etSurname.text)
                    .joinToString(" ") { it.toString().trim() }
                    .ifBlank { "John Doe" }

                LanguageManager.setLanguage(
                    currentLanguageTag,
                    persist = true,
                    context = requireContext()
                )
                toast(getString(R.string.language_updated))

                requireActivity().recreate()
            }
            .addOnFailureListener {
                if (isAdded) {
                    progress.isVisible = false
                    toast("Failed to save")
                }
            }
    }

    // ---------------- Password change ----------------

    private fun showChangePasswordDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_change_password, null)
        val etCurrent = view.findViewById<EditText>(R.id.input_current_password)
        val etNew = view.findViewById<EditText>(R.id.input_new_password)
        val etConfirm = view.findViewById<EditText>(R.id.input_confirm_password)
        val btnClose = view.findViewById<ImageButton>(R.id.btn_close_dialog)
        val btnConfirm = view.findViewById<Button>(R.id.btn_confirm_password)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(view)
            .setCancelable(true)
            .create()

        btnClose.setOnClickListener { dialog.dismiss() }
        btnConfirm.setOnClickListener {
            val cur = etCurrent.text.toString()
            val npw = etNew.text.toString()
            val cnpw = etConfirm.text.toString()

            if (cur.isBlank()) {
                toast("Please enter your current password")
                return@setOnClickListener
            }
            if (npw.length < 6) {
                toast("New password must be at least 6 characters")
                return@setOnClickListener
            }
            if (npw != cnpw) {
                toast("New passwords do not match")
                return@setOnClickListener
            }

            val user = auth.currentUser ?: return@setOnClickListener
            val email = user.email ?: return@setOnClickListener
            progress.isVisible = true

            user.reauthenticate(EmailAuthProvider.getCredential(email, cur))
                .addOnSuccessListener {
                    if (!isAdded) {
                        progress.isVisible = false
                        return@addOnSuccessListener
                    }
                    user.updatePassword(npw)
                        .addOnSuccessListener {
                            if (isAdded) {
                                progress.isVisible = false
                                toast("Password updated successfully")
                                dialog.dismiss()
                            }
                        }
                        .addOnFailureListener {
                            if (isAdded) {
                                progress.isVisible = false
                                toast("Could not update password")
                            }
                        }
                }
                .addOnFailureListener {
                    if (isAdded) {
                        progress.isVisible = false
                        toast("Current password is incorrect")
                    }
                }
        }
        dialog.show()
    }

    // ---------------- Image picking (Gallery + Camera) ----------------

    private fun showPhotoChooser() {
        val menu = PopupMenu(requireContext(), ivPhoto)
        menu.menu.add(getString(R.string.take_a_picture))
        menu.menu.add(getString(R.string.select_from_gallery))
        menu.setOnMenuItemClickListener {
            when (it.title.toString()) {
                getString(R.string.take_a_picture) -> openCamera()
                getString(R.string.select_from_gallery) -> pickFromGallery.launch("image/*")
            }
            true
        }
        menu.show()
    }

    private fun openCamera() {
        val file = createTempImageFile() ?: return
        val uri = FileProvider.getUriForFile(
            requireContext(),
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            file
        )
        cameraTempUri = uri
        takePicture.launch(uri)
    }

    private fun createTempImageFile(): File? = try {
        val name = "IMG_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}"
        val dir = requireContext().getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        File.createTempFile(name, ".jpg", dir)
    } catch (e: Exception) {
        Log.e("ProfilePhoto", "Failed to create temp file", e)
        toast("Could not open camera")
        null
    }

    private fun handlePickedImage(uri: Uri) {
        val uid = auth.currentUser?.uid ?: run {
            toast("Not signed in")
            return
        }
        progress.isVisible = true

        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { compressToBase64(uri) }
            if (result == null) {
                if (isAdded) {
                    progress.isVisible = false
                    toast("Could not read image")
                }
                return@launch
            }

            if (!isAdded) {
                progress.isVisible = false
                return@launch
            }

            val (base64, mime) = result
            val dataUrl = "data:$mime;base64,$base64"

            db.collection("users").document(uid)
                .set(
                    mapOf(
                        "photoBase64" to base64,
                        "photoMime" to mime,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .addOnSuccessListener {
                    if (!isAdded) {
                        progress.isVisible = false
                        return@addOnSuccessListener
                    }
                    Glide.with(this@ProfilePageFragment)
                        .load(dataUrl)
                        .centerCrop()
                        .into(ivPhoto)
                    progress.isVisible = false
                    toast("Profile photo updated")
                }
                .addOnFailureListener {
                    if (isAdded) {
                        progress.isVisible = false
                        toast("Failed to save photo")
                    }
                }
        }
    }

    private fun compressToBase64(
        uri: Uri,
        maxSide: Int = 900,
        maxBytes: Int = 900_000
    ): Pair<String, String>? {
        return try {
            val cr = requireContext().contentResolver

            val probe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, probe) }

            var inSample = 1
            var maxDim = maxOf(probe.outWidth, probe.outHeight)
            while (maxDim / 2 >= maxSide) {
                inSample *= 2
                maxDim /= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = inSample }
            val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null

            val scaled = if (maxOf(bmp.width, bmp.height) > maxSide) {
                val ratio = if (bmp.width >= bmp.height) {
                    maxSide / bmp.width.toFloat()
                } else {
                    maxSide / bmp.height.toFloat()
                }
                Bitmap.createScaledBitmap(
                    bmp,
                    (bmp.width * ratio).toInt().coerceAtLeast(1),
                    (bmp.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else bmp

            val baos = ByteArrayOutputStream()
            var q = 85
            scaled.compress(Bitmap.CompressFormat.JPEG, q, baos)
            while (baos.size() > maxBytes && q > 50) {
                baos.reset()
                q -= 5
                scaled.compress(Bitmap.CompressFormat.JPEG, q, baos)
            }

            val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            base64 to "image/jpeg"
        } catch (_: Exception) {
            null
        }
    }

    // ---------------- Helpers ----------------

    private fun indexOf(spinner: Spinner, value: String): Int {
        val a = spinner.adapter ?: return 0
        for (i in 0 until a.count) {
            if (a.getItem(i)?.toString()?.equals(value, true) == true) return i
        }
        return 0
    }

    private fun indexOfLanguageTag(tag: String?): Int {
        if (tag.isNullOrEmpty()) return 0
        for (i in languageTags.indices) {
            if (languageTags[i].equals(tag, ignoreCase = true)) return i
        }
        return 0
    }

    private fun toast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
}