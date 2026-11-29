package com.linute.linute.MainContent.Global.Articles;

import static org.junit.Assert.assertTrue;

import com.linute.linute.UtilsAndHelpers.BaseSocketActivity;

import org.junit.Test;

public class ArticleActivityTest {

    // A deep-linked article opens in ArticleActivity. Without the socket it crashed on its
    // first impression, and ArticleFragment's like and comment cast it to BaseTaptActivity.
    @Test
    public void deepLinkedArticlesHaveTheSocketAndTheActivityBase() {
        assertTrue(BaseSocketActivity.class.isAssignableFrom(ArticleActivity.class));
    }
}
