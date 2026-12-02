package com.example.gmhsupport

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

val PERMISSOES_LOCALIZACAO = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)

fun temPermissaoLocalizacao(context: Context): Boolean =
    PERMISSOES_LOCALIZACAO.any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

fun localizacaoLigada(context: Context): Boolean {
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return LocationManagerCompat.isLocationEnabled(lm)
}

fun abrirConfiguracoesLocalizacao(context: Context) {
    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
}

@SuppressLint("MissingPermission")
suspend fun localizacaoAtual(context: Context): Location? {
    if (!temPermissaoLocalizacao(context)) return null
    val cliente = LocationServices.getFusedLocationProviderClient(context)
    val cancelar = CancellationTokenSource()
    return suspendCancellableCoroutine { cont ->
        cliente.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancelar.token)
            .addOnSuccessListener { cont.resume(it) }
            .addOnFailureListener { cont.resume(null) }
        cont.invokeOnCancellation { cancelar.cancel() }
    }
}

suspend fun enderecoDe(context: Context, latitude: Double, longitude: Double): String? {
    if (!Geocoder.isPresent()) return null
    val geocoder = Geocoder(context, Locale.forLanguageTag("pt-BR"))
    val lista: List<Address>? = if (Build.VERSION.SDK_INT >= 33) {
        suspendCancellableCoroutine { cont ->
            geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) { cont.resume(addresses) }
                override fun onError(errorMessage: String?) { cont.resume(null) }
            })
        }
    } else {
        withContext(Dispatchers.IO) {
            try {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)
            } catch (e: Exception) { null }
        }
    }
    return lista?.firstOrNull()?.getAddressLine(0)
}

suspend fun coordenadasDe(context: Context, endereco: String): Pair<Double, Double>? {
    if (!Geocoder.isPresent() || endereco.isBlank()) return null
    val geocoder = Geocoder(context, Locale.forLanguageTag("pt-BR"))
    val busca = if (endereco.contains("brasil", ignoreCase = true)) endereco else "$endereco, Brasil"
    val lista: List<Address>? = if (Build.VERSION.SDK_INT >= 33) {
        suspendCancellableCoroutine { cont ->
            geocoder.getFromLocationName(busca, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) { cont.resume(addresses) }
                override fun onError(errorMessage: String?) { cont.resume(null) }
            })
        }
    } else {
        withContext(Dispatchers.IO) {
            try {
                @Suppress("DEPRECATION")
                geocoder.getFromLocationName(busca, 1)
            } catch (e: Exception) { null }
        }
    }
    val a = lista?.firstOrNull() ?: return null
    return Pair(a.latitude, a.longitude)
}

fun abrirRotaNoMaps(context: Context, latitude: Double, longitude: Double) {
    val navegacao = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$latitude,$longitude"))
        .setPackage("com.google.android.apps.maps")
    try {
        context.startActivity(navegacao)
    } catch (e: ActivityNotFoundException) {
        val web = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude")
        context.startActivity(Intent(Intent.ACTION_VIEW, web))
    }
}
