package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class UserPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("inam_ai_user_prefs", Context.MODE_PRIVATE)

    private val _currentUser = MutableStateFlow(loadUser())
    val currentUser: StateFlow<User> = _currentUser

    private val _isDarkMode = MutableStateFlow(prefs.getBoolean("dark_mode", true))
    val isDarkMode: StateFlow<Boolean> = _isDarkMode

    private val _isLoggedIn = MutableStateFlow(prefs.getBoolean("is_logged_in", true)) // default logged in for smooth demo
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn

    init {
        checkAndResetDailyCredits()
    }

    private fun getTodayDateString(): String {
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        return sdf.format(Date())
    }

    private fun checkAndResetDailyCredits() {
        val today = getTodayDateString()
        val lastCreditDate = prefs.getString("last_credit_date", "")
        if (today != lastCreditDate) {
            // Reset daily credits to 0 used
            prefs.edit()
                .putString("last_credit_date", today)
                .putInt("daily_used_credits", 0)
                .apply()
            _currentUser.value = _currentUser.value.copy(dailyAiCreditsUsed = 0)
        }
    }

    private fun loadUser(): User {
        val email = prefs.getString("user_email", "muhammadinam5118@gmail.com") ?: "muhammadinam5118@gmail.com"
        val name = prefs.getString("user_name", "Muhammad Inam") ?: "Muhammad Inam"
        val isPro = prefs.getBoolean("user_is_pro", false)
        val totalCredits = if (isPro) 50 else 10
        val usedCredits = prefs.getInt("daily_used_credits", 0)
        return User(
            email = email,
            displayName = name,
            avatarInitial = name.firstOrNull()?.uppercase() ?: "I",
            isPro = isPro,
            dailyAiCreditsTotal = totalCredits,
            dailyAiCreditsUsed = usedCredits
        )
    }

    fun incrementDailyAiCredits(): Boolean {
        checkAndResetDailyCredits()
        val current = _currentUser.value
        if (current.dailyAiCreditsUsed >= current.dailyAiCreditsTotal) {
            return false // quota exhausted
        }
        val newUsed = current.dailyAiCreditsUsed + 1
        prefs.edit().putInt("daily_used_credits", newUsed).apply()
        _currentUser.value = current.copy(dailyAiCreditsUsed = newUsed)
        return true
    }

    fun resetCreditsForTesting() {
        prefs.edit().putInt("daily_used_credits", 0).apply()
        _currentUser.value = _currentUser.value.copy(dailyAiCreditsUsed = 0)
    }

    fun resetDailyCredits() {
        resetCreditsForTesting()
    }

    fun toggleProTier() {
        val newPro = !_currentUser.value.isPro
        val newTotal = if (newPro) 50 else 10
        prefs.edit().putBoolean("user_is_pro", newPro).apply()
        _currentUser.value = _currentUser.value.copy(
            isPro = newPro,
            dailyAiCreditsTotal = newTotal
        )
    }

    fun login(email: String, name: String) {
        prefs.edit()
            .putBoolean("is_logged_in", true)
            .putString("user_email", email)
            .putString("user_name", name)
            .apply()
        _isLoggedIn.value = true
        _currentUser.value = loadUser()
    }

    fun logout() {
        prefs.edit().putBoolean("is_logged_in", false).apply()
        _isLoggedIn.value = false
    }

    fun updateProfile(name: String) {
        prefs.edit().putString("user_name", name).apply()
        _currentUser.value = _currentUser.value.copy(
            displayName = name,
            avatarInitial = name.firstOrNull()?.uppercase() ?: "I"
        )
    }

    fun updateDisplayName(name: String) {
        updateProfile(name)
    }

    fun setDarkMode(dark: Boolean) {
        prefs.edit().putBoolean("dark_mode", dark).apply()
        _isDarkMode.value = dark
    }
}
