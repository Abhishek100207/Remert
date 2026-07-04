package com.example.remert;

import android.content.Context;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.calendar.Calendar;
import com.google.api.services.calendar.CalendarScopes;
import java.util.Collections;

public class CalendarClient {
    public static Calendar getCalendarService(Context context) {
        // 1. Get the current signed-in Google account
        GoogleSignInAccount account = GoogleSignIn.getLastSignedInAccount(context);

        if (account == null) return null;

        // 2. Create credentials using the Calendar Events scope
        // This tells Google the app has permission to manage events.
        GoogleAccountCredential credential = GoogleAccountCredential.usingOAuth2(
                context, Collections.singleton(CalendarScopes.CALENDAR_EVENTS));
        credential.setSelectedAccount(account.getAccount());

        // 3. Build and return the Calendar Service object
        return new Calendar.Builder(
                new NetHttpTransport(),
                new GsonFactory(),
                credential)
                .setApplicationName("Remert")
                .build();
    }
}