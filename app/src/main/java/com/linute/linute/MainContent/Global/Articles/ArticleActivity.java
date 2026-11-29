package com.linute.linute.MainContent.Global.Articles;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import androidx.fragment.app.Fragment;

import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.BaseSocketActivity;

import java.util.List;

/**
*   Used for deeplinked articles. It is a BaseSocketActivity because the article sends impressions
*   and likes over the socket, and ArticleFragment opens comments through BaseTaptActivity.
* */
public class ArticleActivity extends BaseSocketActivity {

    private static final String TAG = ArticleActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent intent = getIntent();
        Uri data = intent.getData();
        List<String> pathSegments = data.getPathSegments();
        Log.d(TAG, pathSegments.toString());
        String articleId = pathSegments.get(pathSegments.size()-1);

        setContentView(R.layout.activity_article);
        getSupportFragmentManager().beginTransaction().replace(R.id.activity_article, ArticleFragment.newInstance(articleId)).commit();
    }

    @Override
    public void addFragmentToContainer(Fragment fragment) {
        addFragmentToContainer(fragment, null);
    }

    @Override
    public void addFragmentToContainer(Fragment fragment, String tag) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.activity_article, fragment, tag)
                .addToBackStack(null)
                .commit();
    }

    @Override
    public void addFragmentOnTop(Fragment fragment, String tag) {
        getSupportFragmentManager()
                .beginTransaction()
                .add(R.id.activity_article, fragment, tag)
                .addToBackStack(null)
                .commit();
    }
}
