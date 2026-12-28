package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.auth.AuthResult
import com.example.core.auth.GoogleAuthHelper
import com.example.core.auth.LocalAccount
import com.example.core.auth.LocalAccountManager
import com.example.core.auth.LocalAuthResult
import com.example.ui.components.ButtonLabel
import com.example.ui.components.GuardButton
import com.example.ui.components.GuardIconButton
import com.example.ui.components.GuardOutlinedButton
import com.example.ui.components.GuardTextButton
import com.example.ui.theme.LocalIntegrityColors
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

private enum class AuthTab {
  LOCAL,
  GOOGLE,
}

@Composable
fun AuthScreen(
  localAccountManager: LocalAccountManager,
  isGoogleAvailable: Boolean,
  onSignedIn: (FirebaseUser) -> Unit,
  onLocalSignedIn: (LocalAccount) -> Unit,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val integrityColors = LocalIntegrityColors.current

  var activeTab by remember { mutableStateOf(AuthTab.LOCAL) }
  var isCreatingAccount by remember { mutableStateOf(true) }
  var displayName by remember { mutableStateOf("") }
  var identifier by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }

  var isLoading by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    val hasExisting = localAccountManager.hasAnyAccount()
    isCreatingAccount = !hasExisting
  }

  val submitLocalAuth: () -> Unit = {
    if (!isLoading) {
      errorMessage = null
      isLoading = true
      scope.launch {
        val result = if (isCreatingAccount) {
          localAccountManager.register(displayName, identifier, password)
        } else {
          localAccountManager.signIn(identifier, password)
        }
        isLoading = false
        when (result) {
          is LocalAuthResult.Success -> onLocalSignedIn(result.account)
          is LocalAuthResult.Error -> errorMessage = result.message
        }
      }
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surfaceContainerLow,
            MaterialTheme.colorScheme.background,
          )
        )
      )
      .safeDrawingPadding(),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 520.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.size(76.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.Bolt,
            contentDescription = stringResource(R.string.app_name),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onBackground,
      )

      Spacer(modifier = Modifier.height(6.dp))

      Text(
        text = "Sign in with a Local Account (works offline & in GitHub APKs) or connect Google.",
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(20.dp))

      // Mode Toggle: Local Account vs Google
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        FilterChip(
          selected = activeTab == AuthTab.LOCAL,
          onClick = {
            activeTab = AuthTab.LOCAL
            errorMessage = null
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.Person,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          },
          label = { Text("Local Account", maxLines = 1) },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("auth_tab_local"),
        )
        FilterChip(
          selected = activeTab == AuthTab.GOOGLE,
          onClick = {
            activeTab = AuthTab.GOOGLE
            errorMessage = null
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Filled.AccountCircle,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
          },
          label = { Text("Google", maxLines = 1) },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .testTag("auth_tab_google"),
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      if (errorMessage != null) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = integrityColors.failContainer,
          border = BorderStroke(1.dp, integrityColors.fail.copy(alpha = 0.4f)),
          modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .testTag("auth_error_banner"),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Filled.ErrorOutline,
              contentDescription = "Sign-in error",
              tint = integrityColors.fail,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = errorMessage.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = integrityColors.onFailContainer,
            )
          }
        }
      }

      if (activeTab == AuthTab.LOCAL) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, integrityColors.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = if (isCreatingAccount) "Create Local Account" else "Sign In Locally",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              GuardTextButton(
                onClick = {
                  isCreatingAccount = !isCreatingAccount
                  errorMessage = null
                },
                enabled = !isLoading,
                modifier = Modifier.testTag("local_auth_switch_mode_button"),
              ) {
                ButtonLabel(
                  text = if (isCreatingAccount) "Have an account?" else "Create new",
                )
              }
            }

            if (isCreatingAccount) {
              OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(60) },
                label = { Text("Display name") },
                placeholder = { Text("e.g. Alex") },
                leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                  keyboardType = KeyboardType.Text,
                  imeAction = ImeAction.Next,
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("local_display_name_input"),
              )
            }

            OutlinedTextField(
              value = identifier,
              onValueChange = { identifier = it.take(80) },
              label = { Text("Username or email") },
              placeholder = { Text("e.g. alex or alex@example.com") },
              leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("local_identifier_input"),
            )

            OutlinedTextField(
              value = password,
              onValueChange = { password = it.take(100) },
              label = { Text("Password") },
              placeholder = { Text("At least 4 characters") },
              leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
              trailingIcon = {
                GuardIconButton(
                  onClick = { showPassword = !showPassword },
                  modifier = Modifier.testTag("toggle_password_visibility"),
                ) {
                  Icon(
                    imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (showPassword) "Hide password" else "Show password",
                  )
                }
              },
              visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
              singleLine = true,
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
              ),
              keyboardActions = KeyboardActions(onDone = { submitLocalAuth() }),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("local_password_input"),
            )

            GuardButton(
              onClick = submitLocalAuth,
              enabled = !isLoading,
              modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("local_auth_submit_button"),
            ) {
              if (isLoading) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                ButtonLabel(text = if (isCreatingAccount) "Creating account…" else "Signing in…")
              } else {
                ButtonLabel(text = if (isCreatingAccount) "Create Account & Continue" else "Sign In")
              }
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = integrityColors.pass,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Stored securely on this device only (salted SHA-256). Works without Google or internet.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, integrityColors.cardBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            AuthFeatureRow(
              icon = Icons.Filled.Speed,
              title = "Smart Optimizer & Gaming Mode",
              subtitle = "Fast, Regular & Gaming profiles with live benchmarks",
            )
            AuthFeatureRow(
              icon = Icons.Filled.AutoAwesome,
              title = "Private AI Studio",
              subtitle = "Saved chat history, image generation, vision & voice tools",
            )
            AuthFeatureRow(
              icon = Icons.Filled.CloudDone,
              title = "Google Cloud Sync",
              subtitle = "Sync scans, checklists, settings & chats across devices",
            )

            if (!isGoogleAvailable) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = integrityColors.infoContainer,
                border = BorderStroke(1.dp, integrityColors.info.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = "Google Sign-In unavailable",
                    tint = integrityColors.info,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Google Sign-In isn't configured in this APK build (missing google-services.json). Use a Local Account instead — all optimizer, scanner, and ZIP backup tools work 100%.",
                    style = MaterialTheme.typography.bodySmall,
                    color = integrityColors.onInfoContainer,
                  )
                }
              }

              GuardButton(
                onClick = { activeTab = AuthTab.LOCAL },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .testTag("switch_to_local_from_google_button"),
              ) {
                ButtonLabel(text = "Use Local Account Instead")
              }
            } else {
              GuardButton(
                onClick = {
                  if (isLoading) return@GuardButton
                  errorMessage = null
                  isLoading = true
                  scope.launch {
                    when (val res = GoogleAuthHelper.signInWithGoogle(context)) {
                      is AuthResult.Success -> {
                        isLoading = false
                        onSignedIn(res.user)
                      }
                      AuthResult.Cancelled -> {
                        isLoading = false
                        errorMessage = "Google Sign-In was cancelled."
                      }
                      AuthResult.NoCredential -> {
                        isLoading = false
                        errorMessage = "No Google account found on this device. You can use a Local Account instead."
                      }
                      is AuthResult.Error -> {
                        isLoading = false
                        errorMessage = res.message
                      }
                    }
                  }
                },
                enabled = !isLoading,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(52.dp)
                  .testTag("google_sign_in_button"),
              ) {
                if (isLoading) {
                  CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  ButtonLabel(text = "Connecting Google Account…")
                } else {
                  Icon(
                    imageVector = Icons.Filled.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  ButtonLabel(text = stringResource(R.string.auth_continue_google))
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      GuardOutlinedButton(
        onClick = onSkip,
        enabled = !isLoading,
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("skip_sign_in_button"),
      ) {
        ButtonLabel(text = stringResource(R.string.auth_skip_for_now))
      }

      Spacer(modifier = Modifier.height(12.dp))

      Text(
        text = stringResource(R.string.auth_privacy_note),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun AuthFeatureRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
