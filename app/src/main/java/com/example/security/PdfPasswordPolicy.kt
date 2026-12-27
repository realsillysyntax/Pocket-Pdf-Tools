package com.example.security

/**
 * Password strength policy for creating new AES-256 encrypted PDFs.
 *
 * Applied strictly when locking/creating newly protected PDFs. Existing PDFs opened or unlocked
 * with [com.example.pdf.PdfEngine.unlockPdfWithPassword] remain unrestricted so legacy documents
 * continue to open cleanly.
 */
object PdfPasswordPolicy {
  const val MIN_LENGTH = 8
  const val MAX_LENGTH = 128
  const val PASSPHRASE_LENGTH = 12

  sealed interface ValidationResult {
    data object Valid : ValidationResult

    data class Invalid(val reason: String) : ValidationResult
  }

  fun validateNewLockPassword(password: String): ValidationResult {
    if (password.isBlank()) {
      return ValidationResult.Invalid("Enter a PDF password (at least $MIN_LENGTH characters).")
    }
    if (password != password.trim()) {
      return ValidationResult.Invalid("Password cannot start or end with spaces.")
    }
    if (password.length < MIN_LENGTH) {
      return ValidationResult.Invalid("Password must be at least $MIN_LENGTH characters.")
    }
    if (password.length > MAX_LENGTH) {
      return ValidationResult.Invalid("Password must be $MAX_LENGTH characters or fewer.")
    }
    if (password.toSet().size <= 1) {
      return ValidationResult.Invalid("Password cannot consist of a single repeated character.")
    }

    var classes = 0
    if (password.any { it.isLowerCase() }) classes++
    if (password.any { it.isUpperCase() }) classes++
    if (password.any { it.isDigit() }) classes++
    if (password.any { !it.isLetterOrDigit() }) classes++

    val isStrongPassphrase = password.length >= PASSPHRASE_LENGTH && password.toSet().size >= 4
    if (classes < 2 && !isStrongPassphrase) {
      return ValidationResult.Invalid(
        "Mix at least 2 types (letters, numbers, symbols) or use a 12+ character passphrase."
      )
    }
    return ValidationResult.Valid
  }

  fun isValidNewLockPassword(password: String): Boolean =
    validateNewLockPassword(password) is ValidationResult.Valid

  fun requireValidNewLockPassword(password: String): String {
    val result = validateNewLockPassword(password)
    if (result is ValidationResult.Invalid) {
      throw IllegalArgumentException(result.reason)
    }
    return password
  }
}
