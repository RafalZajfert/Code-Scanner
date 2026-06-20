package com.zajfert.codescanner.presentation.components

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.provider.ContactsContract
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.zajfert.codescanner.R
import com.zajfert.codescanner.domain.model.ScanAction
import com.zajfert.codescanner.domain.model.ScannedCode
import com.mudita.mmd.components.buttons.OutlinedButtonMMD
import com.mudita.mmd.components.divider.HorizontalDividerMMD
import com.mudita.mmd.components.snackbar.SnackbarHostMMD
import com.mudita.mmd.components.snackbar.SnackbarHostStateMMD
import com.mudita.mmd.components.snackbar.SnackbarMMD
import com.mudita.mmd.components.top_app_bar.TopAppBarMMD
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanDetailsScreen(
    scannedCode: ScannedCode,
    onBack: () -> Unit,
    onOpenWebView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostStateMMD() }
    val coroutineScope = rememberCoroutineScope()

    BackHandler(onBack = onBack)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHostMMD(
                hostState = snackbarHostState,
                snackbar = { data ->
                    SnackbarMMD(
                        modifier = Modifier
                            .background(color = MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp),
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        dividerColor = MaterialTheme.colorScheme.onSurface,
                        snackbarData = data,
                    )
                },
            )
        },
        topBar = {
            TopAppBarMMD(
                title = { Text(text = scannedCode.title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back_to_scanner),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (scannedCode.fields.isNotEmpty()) {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            modifier = Modifier.padding(12.dp),
                            text = stringResource(R.string.details_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        HorizontalDividerMMD(
                            modifier = Modifier.fillMaxWidth(),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        scannedCode.fields.forEach { field ->
                            DetailRow(
                                label = field.label,
                                value = field.value,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }

            if (scannedCode.webViewUrl.isNullOrBlank() && scannedCode.actions.isEmpty()) {
                return@Column
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (scannedCode.webViewUrl != null) {
                    OutlinedButtonMMD(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        onClick = onOpenWebView,
                    ) {
                        Text(
                            text = stringResource(R.string.open_web_view),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                scannedCode.actions.takeIf { it.isNotEmpty() }?.forEach { action ->
                    val buttonLabel = when {
                        action.uri.startsWith(WIFI_ACTION_URI_PREFIX) -> {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                stringResource(R.string.join_wifi_network)
                            } else {
                                stringResource(R.string.open_wifi_settings)
                            }
                        }

                        action.uri.startsWith(ADD_CONTACT_ACTION_URI_PREFIX) -> stringResource(
                            R.string.add_to_contacts
                        )

                        else -> action.label
                    }
                    OutlinedButtonMMD(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        onClick = {
                            context.openUri(action) { message ->
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(message)
                                }
                            }
                        },
                    ) {
                        Text(
                            text = buttonLabel,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        SelectionContainer {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private fun Context.openUri(
    action: ScanAction,
    onUnavailableAction: (String) -> Unit,
) {
    when {
        action.uri.startsWith(WIFI_ACTION_URI_PREFIX) -> {
            openWifiAction(action, onUnavailableAction)
            return
        }

        action.uri.startsWith(SMS_ACTION_URI_PREFIX) -> {
            openSmsAction(action, onUnavailableAction)
            return
        }

        action.uri.startsWith(ADD_CONTACT_ACTION_URI_PREFIX) -> {
            openAddContactAction(action, onUnavailableAction)
            return
        }
    }

    val intent = Intent(Intent.ACTION_VIEW, action.uri.toUri()).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    startActivitySafely(
        intent = intent,
        message = getString(R.string.no_app_available_for_action),
        onUnavailableAction = onUnavailableAction,
    )
}

private fun Context.openSmsAction(
    action: ScanAction,
    onUnavailableAction: (String) -> Unit,
) {
    val uri = action.uri.toUri()
    val address = uri.getQueryParameter("address").orEmpty()
    val body = uri.getQueryParameter("body").orEmpty()

    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = "smsto:${Uri.encode(address)}".toUri()
        putExtra("sms_body", body)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    startActivitySafely(
        intent = intent,
        message = getString(R.string.no_sms_app_available),
        onUnavailableAction = onUnavailableAction,
    )
}

private fun Context.openAddContactAction(
    action: ScanAction,
    onUnavailableAction: (String) -> Unit,
) {
    val uri = action.uri.toUri()
    val firstName = uri.getQueryParameter("firstName").orEmpty()
    val lastName = uri.getQueryParameter("lastName").orEmpty()
    val fullName = uri.getQueryParameter("fullName").orEmpty()
    val organization = uri.getQueryParameter("organization").orEmpty()
    val jobTitle = uri.getQueryParameter("jobTitle").orEmpty()
    val primaryPhone = uri.getQueryParameter("primaryPhone").orEmpty()
    val homePhone = uri.getQueryParameter("homePhone").orEmpty()
    val workPhone = uri.getQueryParameter("workPhone").orEmpty()
    val mobilePhone = uri.getQueryParameter("mobilePhone").orEmpty()
    val faxPhone = uri.getQueryParameter("faxPhone").orEmpty()
    val email = uri.getQueryParameter("email").orEmpty()
    val website = uri.getQueryParameter("website").orEmpty()
    val addressStreet = uri.getQueryParameter("addressStreet").orEmpty()
    val addressCity = uri.getQueryParameter("addressCity").orEmpty()
    val addressRegion = uri.getQueryParameter("addressRegion").orEmpty()
    val addressPostalCode = uri.getQueryParameter("addressPostalCode").orEmpty()
    val addressCountry = uri.getQueryParameter("addressCountry").orEmpty()

    val dataRows = arrayListOf<ContentValues>().apply {
        if (firstName.isNotBlank() || lastName.isNotBlank()) {
            add(
                ContentValues().apply {
                    put(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                    )
                    if (fullName.isNotBlank()) {
                        put(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, fullName)
                    }
                    put(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, firstName)
                    put(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME, lastName)
                },
            )
        }

        addPhoneRow(primaryPhone, ContactsContract.CommonDataKinds.Phone.TYPE_MAIN)
        addPhoneRow(homePhone, ContactsContract.CommonDataKinds.Phone.TYPE_HOME)
        addPhoneRow(workPhone, ContactsContract.CommonDataKinds.Phone.TYPE_WORK)
        addPhoneRow(mobilePhone, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
        addPhoneRow(faxPhone, ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK)

        if (email.isNotBlank()) {
            add(
                ContentValues().apply {
                    put(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
                    )
                    put(ContactsContract.CommonDataKinds.Email.ADDRESS, email)
                    put(
                        ContactsContract.CommonDataKinds.Email.TYPE,
                        ContactsContract.CommonDataKinds.Email.TYPE_WORK
                    )
                },
            )
        }

        if (website.isNotBlank()) {
            add(
                ContentValues().apply {
                    put(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE
                    )
                    put(ContactsContract.CommonDataKinds.Website.URL, website)
                    put(
                        ContactsContract.CommonDataKinds.Website.TYPE,
                        ContactsContract.CommonDataKinds.Website.TYPE_WORK
                    )
                },
            )
        }

        if (organization.isNotBlank() || jobTitle.isNotBlank()) {
            add(
                ContentValues().apply {
                    put(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE
                    )
                    put(ContactsContract.CommonDataKinds.Organization.COMPANY, organization)
                    put(ContactsContract.CommonDataKinds.Organization.TITLE, jobTitle)
                    put(
                        ContactsContract.CommonDataKinds.Organization.TYPE,
                        ContactsContract.CommonDataKinds.Organization.TYPE_WORK
                    )
                },
            )
        }

        if (
            addressStreet.isNotBlank() ||
            addressCity.isNotBlank() ||
            addressRegion.isNotBlank() ||
            addressPostalCode.isNotBlank() ||
            addressCountry.isNotBlank()
        ) {
            add(
                ContentValues().apply {
                    put(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE
                    )
                    put(ContactsContract.CommonDataKinds.StructuredPostal.STREET, addressStreet)
                    put(ContactsContract.CommonDataKinds.StructuredPostal.CITY, addressCity)
                    put(ContactsContract.CommonDataKinds.StructuredPostal.REGION, addressRegion)
                    put(
                        ContactsContract.CommonDataKinds.StructuredPostal.POSTCODE,
                        addressPostalCode
                    )
                    put(ContactsContract.CommonDataKinds.StructuredPostal.COUNTRY, addressCountry)
                    put(
                        ContactsContract.CommonDataKinds.StructuredPostal.TYPE,
                        ContactsContract.CommonDataKinds.StructuredPostal.TYPE_HOME
                    )
                },
            )
        }
    }

    val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
        type = ContactsContract.RawContacts.CONTENT_TYPE
        if (fullName.isNotBlank()) putExtra(ContactsContract.Intents.Insert.NAME, fullName)
        putParcelableArrayListExtra(ContactsContract.Intents.Insert.DATA, dataRows)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    startActivitySafely(
        intent = intent,
        message = getString(R.string.no_contacts_app_available),
        onUnavailableAction = onUnavailableAction,
    )
}

private fun ArrayList<ContentValues>.addPhoneRow(number: String, type: Int) {
    if (number.isBlank()) return
    add(
        ContentValues().apply {
            put(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
            )
            put(ContactsContract.CommonDataKinds.Phone.NUMBER, number)
            put(ContactsContract.CommonDataKinds.Phone.TYPE, type)
        },
    )
}

private fun Context.openWifiAction(
    action: ScanAction,
    onUnavailableAction: (String) -> Unit,
) {
    val uri = action.uri.toUri()
    val ssid = uri.getQueryParameter("ssid").orEmpty()
    val password = uri.getQueryParameter("password").orEmpty()
    val security = uri.getQueryParameter("security").orEmpty().uppercase()
    val isHidden = uri.getQueryParameter("hidden").orEmpty().equals("true", ignoreCase = true)

    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && ssid.isNotBlank()) {
        Intent(Settings.ACTION_WIFI_ADD_NETWORKS).apply {
            putParcelableArrayListExtra(
                Settings.EXTRA_WIFI_NETWORK_LIST,
                arrayListOf(
                    WifiNetworkSuggestionBuilder(
                        ssid = ssid,
                        password = password,
                        security = security,
                        isHidden = isHidden,
                    ).build(),
                ),
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    } else {
        Intent(Settings.ACTION_WIFI_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    startActivitySafely(
        intent = intent,
        message = getString(R.string.no_wifi_app_available),
        onUnavailableAction = onUnavailableAction,
    )
}

private fun Context.startActivitySafely(
    intent: Intent,
    message: String,
    onUnavailableAction: (String) -> Unit,
) {
    runCatching {
        startActivity(intent)
    }.onFailure { error ->
        if (error is ActivityNotFoundException || error is SecurityException) {
            onUnavailableAction(message)
        } else {
            throw error
        }
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private class WifiNetworkSuggestionBuilder(
    private val ssid: String,
    private val password: String,
    private val security: String,
    private val isHidden: Boolean,
) {
    fun build(): WifiNetworkSuggestion {
        val builder = WifiNetworkSuggestion.Builder()
            .setSsid(ssid)
            .setIsHiddenSsid(isHidden)

        when {
            security.contains("WPA") && password.isNotBlank() -> builder.setWpa2Passphrase(password)
            security.contains("WEP") && password.isNotBlank() -> builder.setWpa2Passphrase(password)
            password.isBlank() || security == "OPEN" || security == "NOPASS" -> Unit
            else -> builder.setWpa2Passphrase(password)
        }

        return builder.build()
    }
}

private const val WIFI_ACTION_URI_PREFIX = "codescanner://wifi-connect"
private const val SMS_ACTION_URI_PREFIX = "codescanner://sms-send"
private const val ADD_CONTACT_ACTION_URI_PREFIX = "codescanner://add-contact"
