package com.krishigyan.LeadManagement.smoke;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.krishigyan.LeadManagement.MainActivity;
import com.krishigyan.LeadManagement.R;
import com.krishigyan.LeadManagement.ui.auth.AuthActivity;
import com.krishigyan.LeadManagement.utils.UserSession;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class LoginTest {

    @Before
    public void setUp() throws Exception {
        SmokeTestSupport.assertEmulatorModeEnabled();
        SmokeTestSupport.seedAndLoginAdmin();
        SmokeTestSupport.clearLoginState();
    }

    @Test
    public void loginWithPhonePassword_opensMainAndStoresSession() {
        try (ActivityScenario<AuthActivity> ignored = ActivityScenario.launch(AuthActivity.class)) {
            onView(withId(R.id.et_phone)).perform(
                    replaceText(SmokeTestSupport.ADMIN_PHONE_INPUT),
                    closeSoftKeyboard()
            );
            onView(withId(R.id.et_password)).perform(
                    replaceText(SmokeTestSupport.ADMIN_PASSWORD),
                    closeSoftKeyboard()
            );
            onView(withId(R.id.btn_login)).perform(click());

            assertTrue("Session did not become logged in", SmokeTestSupport.waitUntil(
                    UserSession::isLoggedIn,
                    15000L
            ));
            Activity resumed = SmokeTestSupport.getResumedActivity();
            assertTrue("Expected MainActivity after login", resumed instanceof MainActivity);
            assertEquals("Role should resolve as ADMIN", "ADMIN", UserSession.getCurrentUserRole());
        }
    }
}
