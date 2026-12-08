package com.nezyops.echo.core
import android.content.Context
object AppSettings{private const val K="reduced_animation"
 fun loadReducedAnimation(ctx:Context):Boolean=ctx.getSharedPreferences("echo_settings",Context.MODE_PRIVATE).getBoolean(K,false)
 fun saveReducedAnimation(ctx:Context,v:Boolean){ctx.getSharedPreferences("echo_settings",Context.MODE_PRIVATE).edit().putBoolean(K,v).apply()}}
