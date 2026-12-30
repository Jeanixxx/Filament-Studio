package com.aurora;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Base64;
import java.nio.charset.StandardCharsets;

/** Llama al Taller igual que AppLinks de Aurora y devuelve la respuesta en base64: am broadcast -n com.aurora/.Llama --es m run --es id x --es j (base64). */
public class Llama extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent i) {
        String r;
        try {
            Bundle b = new Bundle();
            String j = i.getStringExtra("j");
            b.putString("json", j == null ? "{}" : new String(Base64.decode(j, Base64.URL_SAFE), StandardCharsets.UTF_8));
            Bundle out = ctx.getContentResolver().call("mx.taller.app.aurora", i.getStringExtra("m"), i.getStringExtra("id"), b);
            r = out == null ? "nada" : out.getString("result");
        } catch (Exception e) { r = "falla: " + e; }
        setResultData(Base64.encodeToString(String.valueOf(r).getBytes(StandardCharsets.UTF_8), Base64.URL_SAFE | Base64.NO_WRAP));
    }
}
