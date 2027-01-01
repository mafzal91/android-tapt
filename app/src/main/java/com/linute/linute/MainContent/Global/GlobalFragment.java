package com.linute.linute.MainContent.Global;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import androidx.annotation.Nullable;
import com.google.android.material.appbar.AppBarLayout;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.appcompat.widget.Toolbar;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.linute.linute.API.LSDKGlobal;
import com.linute.linute.MainContent.Chat.RoomsActivityFragment;
import com.linute.linute.MainContent.EventBuses.NewMessageBus;
import com.linute.linute.MainContent.EventBuses.NewMessageEvent;
import com.linute.linute.MainContent.EventBuses.NotificationEvent;
import com.linute.linute.MainContent.EventBuses.NotificationEventBus;
import com.linute.linute.MainContent.EventBuses.NotificationsCounterSingleton;
import com.linute.linute.MainContent.Global.Articles.Article;
import com.linute.linute.MainContent.Global.Articles.ArticleFragment;
import com.linute.linute.MainContent.MainActivity;
import com.linute.linute.R;
import com.linute.linute.UtilsAndHelpers.BaseFragment;
import com.linute.linute.UtilsAndHelpers.ImpressionHelper;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.functions.Consumer;
import io.reactivex.rxjava3.schedulers.Schedulers;

/**
 * Created by QiFeng on 5/14/16.
 */
public class GlobalFragment extends BaseFragment implements GlobalChoicesAdapter.GoToTrend {

    private static GlobalFragment instance;

    public static GlobalFragment getInstance() {
        if (instance == null) {
            instance = new GlobalFragment();
        }
        return instance;
    }

    /** The next one starts empty. */
    public static void forgetInstance() {
        instance = null;
    }

    private static final String TAG = GlobalFragment.class.getSimpleName();

    private RecyclerView vRecycler;
    private SwipeRefreshLayout vSwipe;
    private GlobalChoicesAdapter mGlobalChoicesAdapter;
    private LinkedList<GlobalChoiceItem> mGlobalChoiceItems = new LinkedList<>();
    private Toolbar vToolbar;
    private AppBarLayout vAppBarLayout;

    private View vNotificationIndicator;
    private TextView vNotificationCounter;

    private TextView vUpdateCounter;
    private View vUpdateNotification;

    private View vEmpty;

    // News and Trends load separately and each fills its own section, so a trends
    // failure leaves News and the Hottest and Friends shortcuts alone
    private List<GlobalChoiceItem> mArticles = new ArrayList<>();
    private List<GlobalChoiceItem> mTrends = new ArrayList<>();
    private boolean mLoadingArticles;
    private boolean mLoadingTrends;

    // The browser takes a moment to cover the card, and a second tap in it is the same visit
    private static final long SAME_VISIT_MS = 1000;
    private long mSourceOpenedAt = -SAME_VISIT_MS;

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_global_choices, container, false);

        if (mGlobalChoicesAdapter == null) {
            mGlobalChoicesAdapter = new GlobalChoicesAdapter(getContext(), mGlobalChoiceItems);
        }
        mGlobalChoicesAdapter.setGoToTrend(this);

        vEmpty = root.findViewById(R.id.empty_view);
        vAppBarLayout = (AppBarLayout) root.findViewById(R.id.appbar_layout);
        vRecycler = (RecyclerView) root.findViewById(R.id.recycler_view);
        vSwipe = (SwipeRefreshLayout) root.findViewById(R.id.swipe_refresh);

        mGlobalChoicesAdapter.setRequestManager(Glide.with(this));

        vRecycler.setAdapter(mGlobalChoicesAdapter);

        GridLayoutManager manager = new GridLayoutManager(getContext(), 2);
        manager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                //headers are 1 span
                switch (mGlobalChoiceItems.get(position).type) {
                    case GlobalChoiceItem.TYPE_HEADER_FRIEND:
                    case GlobalChoiceItem.TYPE_HEADER_HOT:
                        return 1;
                    default:
                        return 2;
                }
            }
        });

        vRecycler.setLayoutManager(manager);
        vRecycler.setHasFixedSize(true);

        vToolbar = (Toolbar) root.findViewById(R.id.toolbar);
        vToolbar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                vRecycler.scrollToPosition(0);
            }
        });
        vToolbar.inflateMenu(R.menu.people_fragment_menu);
        vToolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity activity = (MainActivity) getActivity();
                if (activity != null) activity.openDrawer();
            }
        });

        View update = vToolbar.getMenu().findItem(R.id.menu_updates).getActionView();
        update.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity activity = (MainActivity) getActivity();
                if (activity != null)
                    activity.addActivityFragment();
            }
        });

        vUpdateNotification = update.findViewById(R.id.notification);
        vUpdateCounter = (TextView) vUpdateNotification.findViewById(R.id.notification_count);

        vToolbar.setNavigationIcon(NotificationsCounterSingleton.getInstance().hasNewPosts() ?
                R.drawable.nav_icon : R.drawable.ic_action_navigation_menu);

        View chat = vToolbar.getMenu().findItem(R.id.menu_chat).getActionView();
        chat.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity activity = (MainActivity) getActivity();
                if (activity != null)
                    activity.addFragmentToContainer(RoomsActivityFragment.getInstance(), RoomsActivityFragment.TAG);
            }
        });
        vNotificationIndicator = chat.findViewById(R.id.notification);
        vNotificationCounter = (TextView) chat.findViewById(R.id.notification_count);

        vSwipe.setOnRefreshListener(new SwipeRefreshLayout.OnRefreshListener() {
            @Override
            public void onRefresh() {
                loadSections();
            }
        });

        return root;
    }


    @Override
    public void onResume() {
        super.onResume();

        if (getFragmentState() == FragmentState.NEEDS_UPDATING) {
            vSwipe.post(new Runnable() {
                @Override
                public void run() {
                    vSwipe.setRefreshing(true);
                }
            });
            loadSections();
        } else if (mGlobalChoiceItems.isEmpty()) {
            vEmpty.setVisibility(View.VISIBLE);
        }


        NotificationsCounterSingleton singleton = NotificationsCounterSingleton.getInstance();

        int count = singleton.getNumOfNewActivities();
        vUpdateNotification.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        vUpdateCounter.setText(count < 100 ? count + "" : "+");

        count = singleton.getNumMessages();

        vNotificationIndicator.setVisibility(singleton.hasMessage() ? View.VISIBLE : View.GONE);
        vNotificationCounter.setText(count < 100 ? count + "" : "+");

        mChatSubscription = NewMessageBus
                .getInstance()
                .getObservable()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(mNewMessageSubscriber);

        mNotificationSubscription = NotificationEventBus
                .getInstance()
                .getObservable()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(mNotificationEventAction1);

    }

    @Override
    public void onPause() {
        super.onPause();
        vAppBarLayout.setExpanded(true, false);

        if (mChatSubscription != null) {
            mChatSubscription.dispose();
        }

        if (mNotificationSubscription != null) {
            mNotificationSubscription.dispose();
        }
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        mGlobalChoiceItems.clear();

        if (vSwipe != null)
            vSwipe.post(new Runnable() {
                @Override
                public void run() {
                    vSwipe.setRefreshing(true);
                }
            });

        loadSections();
    }

    private void loadSections() {
        getArticles();
        getTrends();
    }

    private void getArticles() {
        setFragmentState(FragmentState.LOADING_DATA);
        mLoadingArticles = true;

        new LSDKGlobal(getContext()).getArticles(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            mLoadingArticles = false;
                            stopRefreshingWhenLoaded();
                            Utils.showBadConnectionToast(getActivity());
                        }
                    });
                }
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {

                    try {
                        JSONArray articles = new JSONObject(response.body().string()).getJSONArray("articles");

                        //Log.d(TAG, "onResponse: " + articles.toString(4));
                        final List<GlobalChoiceItem> tempList = new ArrayList<>();

                        for (int i = 0; i < articles.length(); i++) {
                            try {
                                tempList.add(new Article(articles.getJSONObject(i)));
                            } catch (JSONException e) {
                                e.printStackTrace();
                            }
                        }

                        if (getActivity() != null) {
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    mLoadingArticles = false;
                                    stopRefreshingWhenLoaded();
                                    mArticles = tempList;
                                    showSections();
                                    setFragmentState(FragmentState.NEEDS_UPDATING);
                                }
                            });
                        }
                    } catch (JSONException e) {
                        e.printStackTrace();
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    mLoadingArticles = false;
                                    stopRefreshingWhenLoaded();
                                    Utils.showServerErrorToast(getActivity());
                                }
                            });
                        }
                    }
                } else {
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                mLoadingArticles = false;
                                stopRefreshingWhenLoaded();
                                Utils.showServerErrorToast(getActivity());
                            }
                        });
                    }
                }
            }
        });
    }

    // A failed load keeps the trends already shown, or none the first time. It shows no
    // toast: News already reports a bad connection, and Global works without trends.
    private void getTrends() {
        mLoadingTrends = true;

        new LSDKGlobal(getContext()).getTrending(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                Log.w(TAG, "Couldn't load trends", e);
                showTrends(null);
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                List<GlobalChoiceItem> trends = null;
                if (response.isSuccessful()) {
                    try {
                        trends = GlobalSections.trendsFrom(new JSONObject(response.body().string()));
                    } catch (JSONException e) {
                        Log.w(TAG, "Couldn't read trends", e);
                    }
                } else {
                    Log.w(TAG, "Couldn't load trends: HTTP " + response.code());
                    response.close();
                }
                showTrends(trends);
            }
        });
    }

    // trends is null when they didn't load
    private void showTrends(@Nullable final List<GlobalChoiceItem> trends) {
        if (getActivity() == null) return;
        getActivity().runOnUiThread(new Runnable() {
            @Override
            public void run() {
                mLoadingTrends = false;
                stopRefreshingWhenLoaded();
                if (trends != null) {
                    mTrends = trends;
                    showSections();
                }
            }
        });
    }

    private void showSections() {
        mGlobalChoiceItems.clear();
        mGlobalChoiceItems.addAll(GlobalSections.build(mTrends, mArticles));
        if (isViewLoaded()) {
            mGlobalChoicesAdapter.notifyDataSetChanged();
            vEmpty.setVisibility(mGlobalChoiceItems.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private void stopRefreshingWhenLoaded() {
        if (isViewLoaded() && !mLoadingArticles && !mLoadingTrends) vSwipe.setRefreshing(false);
    }

    private boolean isViewLoaded() {
        return getView() != null;
    }

    @Override
    public void resetFragment() {
        vRecycler.scrollToPosition(0);
    }


    private Disposable mChatSubscription;
    private Consumer<NewMessageEvent> mNewMessageSubscriber = new Consumer<NewMessageEvent>() {
        @Override
        public void accept(NewMessageEvent event) {
            int count = NotificationsCounterSingleton.getInstance().getNumMessages();
            vNotificationIndicator.setVisibility(event.hasNewMessage() ? View.VISIBLE : View.GONE);
            vNotificationCounter.setText(count < 100 ? count + "" : "+");
        }
    };


    private Disposable mNotificationSubscription;
    private Consumer<NotificationEvent> mNotificationEventAction1 = new Consumer<NotificationEvent>() {
        @Override
        public void accept(NotificationEvent notificationEvent) {
            if (notificationEvent.getType() == NotificationEvent.DISCOVER) {
                vToolbar.setNavigationIcon(notificationEvent.hasNotification() ? R.drawable.nav_icon : R.drawable.ic_action_navigation_menu);
            } else if (notificationEvent.getType() == NotificationEvent.ACTIVITY) {
                int count = NotificationsCounterSingleton.getInstance().getNumOfNewActivities();
                vUpdateNotification.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
                vUpdateCounter.setText(count < 100 ? count + "" : "+");
            }
        }
    };

    @Override
    public void goToTrend(GlobalChoiceItem item) {
        MainActivity activity = (MainActivity) getActivity();
        if (activity != null) {
            if (item.type == GlobalChoiceItem.TYPE_ARTICLE) {
                if (!openSource(activity, (Article) item))
                    activity.addFragmentToContainer(ArticleFragment.newInstance(((Article) item)));
            } else
                activity.addFragmentToContainer(TrendingPostsFragment.newInstance(item), "TREND");
        }
    }

    /** Opens the article's source in the browser, or returns false when the article itself should open. */
    private boolean openSource(MainActivity activity, Article article) {
        Uri link = article.sourceLink();
        if (link == null) return false;
        if (SystemClock.elapsedRealtime() - mSourceOpenedAt < SAME_VISIT_MS) return true;
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, link));
        } catch (ActivityNotFoundException e) {
            // A phone without a browser
            return false;
        }
        mSourceOpenedAt = SystemClock.elapsedRealtime();

        // ArticleFragment counts the view of an article that opens in the app
        String userId = activity.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
                .getString("userID", "");
        ImpressionHelper.sendImpressionsAsync(null, userId, article.getPostId());
        return true;
    }

    private void addTestArticle(ArrayList<GlobalChoiceItem> items) {
        try {
            items.add(new Article(ARTICLE_JSON));
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        mGlobalChoicesAdapter.setRequestManager(null);
    }


    public static JSONObject ARTICLE_JSON;

    static {
        try {
            ARTICLE_JSON = new JSONObject(
                    "{"
                            + "	\"id\" : \"0\","
                            + "	\"date\" : \"04/05/2016\","
                            + "	\"publisher\" : \"Mikhail Foenko\","
                            + "	\"authors\" : [\"Mikhail Foenko\"],"
                            + "	\"color\" : \"FFFFFF\","
                            + "	\"title\" : \"Somethign about CCNY\","
                            + "	\"image\" : \"http://ccnycampus.org/wp-content/blogs.dir/5/files/2016/09/Screen-Shot-2016-09-15-at-3.48.40-PM.png\","
                            + "	\"content\" : ["
                            + "		{"
                            + "			\"type\":\"paragraph\","
                            + "			\"data\":\"lisa stole money or some shit\""
                            + "		},"
                            + "		{"
                            + "			\"type\":\"image\","
                            + "			\"data\":\"http://ccnycampus.org/wp-content/blogs.dir/5/files/2016/09/Screen-Shot-2016-09-15-at-3.48.40-PM.png\""
                            + "		}"
                            + "	]"
                            + "}");
        } catch (JSONException e) {
            e.printStackTrace();
            ARTICLE_JSON = new JSONObject();
        }
    }
}
