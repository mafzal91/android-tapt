package com.linute.linute.MainContent.Settings;

import androidx.appcompat.app.AppCompatActivity;
import android.os.Bundle;
import androidx.appcompat.widget.Toolbar;
import android.text.method.ScrollingMovementMethod;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.TextView;

import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.BaseSocketActivity;

import java.io.IOException;
import java.io.InputStream;
import java.util.Scanner;

public class AttributionsActivity extends BaseSocketActivity {


    private TextView mAttributionsText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_attributions);

        mAttributionsText = (TextView) findViewById(R.id.attributions_text_view);
        mAttributionsText.setText(readAttributions());
        mAttributionsText.setMovementMethod(new ScrollingMovementMethod());

        Toolbar toolbar = (Toolbar) findViewById(R.id.attributions_toolbar);
        toolbar.setTitle("Attributions");
        toolbar.setNavigationIcon(R.drawable.ic_action_navigation_arrow_back_inverted);
        setSupportActionBar(toolbar);
    }

    // A file, because the build replaces a string over 32 KB with "STRING_TOO_LARGE"
    private String readAttributions() {
        try (InputStream in = getResources().openRawResource(R.raw.attributions);
             Scanner text = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
            return text.next();
        } catch (IOException e) {
            throw new IllegalStateException(e); // it is part of the app
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home){
            onBackPressed();
            return true;
        }else {
            return super.onOptionsItemSelected(item);
        }
    }
}
