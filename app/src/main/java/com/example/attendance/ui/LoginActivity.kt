package com.example.attendance.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.attendance.R
import com.example.attendance.data.Repository
import com.example.attendance.databinding.ActivityLoginBinding
import com.example.attendance.model.Role
import com.example.attendance.util.Async
import com.example.attendance.util.Session

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var repo: Repository
    private lateinit var session: Session

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        repo = Repository(this)
        session = Session(this)

        val savedRole = session.role
        if (session.isLoggedIn && savedRole != null) {
            openHome(savedRole)
            return
        }

        binding.loginButton.setOnClickListener { attemptLogin() }
    }

    private fun attemptLogin() {
        val username = binding.usernameInput.text.toString().trim()
        val password = binding.passwordInput.text.toString()
        if (username.isEmpty() || password.isEmpty()) {
            toast(R.string.error_fields_required)
            return
        }

        binding.loginButton.isEnabled = false
        Async.run({ repo.login(username, password) }) { result ->
            binding.loginButton.isEnabled = true
            if (isFinishing) return@run

            val user = result.getOrNull()
            if (user == null) {
                toast(R.string.error_invalid_credentials)
            } else {
                session.save(user)
                openHome(user.role)
            }
        }
    }

    private fun openHome(role: Role) {
        startActivity(Intent(this, homeFor(role)))
        finish()
    }
}
