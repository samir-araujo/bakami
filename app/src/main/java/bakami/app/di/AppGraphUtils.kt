package bakami.app.di

import android.content.Context
import bakami.core.metro.metroGraph

val Context.appGraph get() = metroGraph<AppGraph>()
