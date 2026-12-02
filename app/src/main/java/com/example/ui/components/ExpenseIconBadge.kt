package com.example.ui.components

import android.annotation.SuppressLint
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.BrandEntry
import com.example.domain.ExpenseCategory
import com.example.domain.ExpenseIconClassifier
import com.example.domain.ExpenseIconMatch
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceWhite

@DrawableRes
private fun ExpenseCategory.toDrawableRes(): Int = when (this) {
    ExpenseCategory.HAMBURGUESA -> R.drawable.ic_cat_hamburguesa
    ExpenseCategory.PIZZA -> R.drawable.ic_cat_pizza
    ExpenseCategory.COMIDA -> R.drawable.ic_cat_comida
    ExpenseCategory.HELADO -> R.drawable.ic_cat_helado
    ExpenseCategory.CAFE -> R.drawable.ic_cat_cafe
    ExpenseCategory.PANADERIA -> R.drawable.ic_cat_panaderia
    ExpenseCategory.MERCADO -> R.drawable.ic_cat_mercado
    ExpenseCategory.FARMACIA -> R.drawable.ic_cat_farmacia
    ExpenseCategory.ROPA -> R.drawable.ic_cat_ropa
    ExpenseCategory.GASOLINA -> R.drawable.ic_cat_gasolina
    ExpenseCategory.TAXI -> R.drawable.ic_cat_taxi
    ExpenseCategory.AUTOBUS -> R.drawable.ic_cat_autobus
    ExpenseCategory.TELEFONO -> R.drawable.ic_cat_telefono
    ExpenseCategory.INTERNET -> R.drawable.ic_cat_internet
    ExpenseCategory.ELECTRICIDAD -> R.drawable.ic_cat_electricidad
    ExpenseCategory.AGUA -> R.drawable.ic_cat_agua
    ExpenseCategory.VIVIENDA -> R.drawable.ic_cat_vivienda
    ExpenseCategory.SALUD -> R.drawable.ic_cat_salud
    ExpenseCategory.ESTUDIOS -> R.drawable.ic_cat_estudios
    ExpenseCategory.GIMNASIO -> R.drawable.ic_cat_gimnasio
}

@SuppressLint("DiscouragedApi")
@Composable
fun OfficialBrandLogoBadge(
    brand: BrandEntry,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val context = LocalContext.current
    val officialLogoResId = remember(brand.logoResName) {
        context.resources.getIdentifier(
            brand.logoResName,
            "drawable",
            context.packageName
        )
    }
    if (officialLogoResId != 0) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(SurfaceWhite)
                .border(1.dp, OutlineSubtle, CircleShape)
                .padding(2.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = officialLogoResId),
                contentDescription = brand.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    } else {
        IllustratedVectorBadge(
            resId = brand.fallbackCategory.toDrawableRes(),
            contentDescription = brand.displayName,
            size = size,
            modifier = modifier
        )
    }
}

@Composable
fun ExpenseIconBadge(
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val match = remember(description) { ExpenseIconClassifier.classify(description) }

    when (match) {
        is ExpenseIconMatch.Brand -> {
            OfficialBrandLogoBadge(
                brand = match.entry,
                size = size,
                modifier = modifier
            )
        }
        is ExpenseIconMatch.Category -> {
            IllustratedVectorBadge(
                resId = match.category.toDrawableRes(),
                contentDescription = match.category.label,
                size = size,
                modifier = modifier
            )
        }
        ExpenseIconMatch.Generic -> {
            IllustratedVectorBadge(
                resId = R.drawable.ic_cat_generico,
                contentDescription = "Gasto",
                size = size,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun IllustratedVectorBadge(
    @DrawableRes resId: Int,
    contentDescription: String,
    size: Dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
    )
}
