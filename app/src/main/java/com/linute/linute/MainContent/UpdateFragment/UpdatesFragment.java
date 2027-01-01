package com.linute.linute.MainContent.UpdateFragment;

import android.os.Bundle;
import android.os.Handler;
import androidx.annotation.Nullable;
import com.google.android.material.appbar.AppBarLayout;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.appcompat.widget.Toolbar;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import com.bumptech.glide.Glide;
import com.linute.linute.API.API_Methods;
import com.linute.linute.API.LSDKActivity;
import com.linute.linute.MainContent.Chat.RoomsActivityFragment;
import com.linute.linute.MainContent.EventBuses.NewMessageBus;
import com.linute.linute.MainContent.EventBuses.NewMessageEvent;
import com.linute.linute.MainContent.EventBuses.NotificationEvent;
import com.linute.linute.MainContent.EventBuses.NotificationEventBus;
import com.linute.linute.MainContent.EventBuses.NotificationsCounterSingleton;
import com.linute.linute.MainContent.MainActivity;
import com.linute.linute.R;
import com.linute.linute.Socket.TaptSocket;
import com.linute.linute.UtilsAndHelpers.BaseFragment;
import com.linute.linute.UtilsAndHelpers.LoadMoreViewHolder;
import com.linute.linute.UtilsAndHelpers.Utils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import io.reactivex.rxjava3.disposables.Disposable;
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers;
import io.reactivex.rxjava3.functions.Consumer;
import io.reactivex.rxjava3.schedulers.Schedulers;

/**
 * Created by QiFeng on 1/6/16.
 */
public class UpdatesFragment extends BaseFragment {

    public static final String TAG = UpdatesFragment.class.getSimpleName();
    private RecyclerView mUpdatesRecyclerView;
    private SwipeRefreshLayout mSwipeRefreshLayout;

    private UpdatesAdapter mUpdatesAdapter;

    private ArrayList<Update> mRecentUpdates = new ArrayList<>();
    private ArrayList<Update> mOldUpdates = new ArrayList<>();

    private View mEmptyView;

    private AppBarLayout mAppBarLayout;

    private View mNotificationIndicator;
    private TextView vNotificationCounter;

    /** The server's number that the list stands for. -1 is none, then it loads again. */
    private int mKnownUnread = -1;

    /** The list was just loaded, and the next number is the one it stands for. */
    private boolean mAskedForCount = false;

    private boolean mMarkingAll = false;

    private Handler mHandler = new Handler();


    private boolean mCanLoadMore = true;
    private int mSkip = 0;

    public UpdatesFragment() {
    }

    private static UpdatesFragment instance;
    public static UpdatesFragment getInstance(){
        if(instance == null){
            instance = new UpdatesFragment();
        }
        return instance;
    }

    /** The next one starts empty. */
    public static void forgetInstance() {
        instance = null;
    }


    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (mUpdatesAdapter == null)
            mUpdatesAdapter = new UpdatesAdapter(getContext(), mRecentUpdates, mOldUpdates);

        mCountSubscription = NotificationEventBus
                .getInstance()
                .getObservable()
                .filter(event -> event.getType() == NotificationEvent.ACTIVITY)
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(event -> {
                    if (mAskedForCount) mKnownUnread = NotificationsCounterSingleton.getInstance().getNumOfNewActivities();
                    mAskedForCount = false;
                    // The first heading has the button to mark all
                    if (mUpdatesAdapter.getItemCount() > 0) mUpdatesAdapter.notifyItemChanged(0);
                });
    }

    @Nullable
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View rootView = inflater.inflate(R.layout.fragment_updates, container, false);

        mUpdatesRecyclerView = (RecyclerView) rootView.findViewById(R.id.updatesFragment_recycler_view);
        mSwipeRefreshLayout = (SwipeRefreshLayout) rootView.findViewById(R.id.updatesFragment_swipe_refresh);
        mAppBarLayout = (AppBarLayout) rootView.findViewById(R.id.appbar_layout);

        Toolbar toolbar = (Toolbar) rootView.findViewById(R.id.toolbar);
        toolbar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mUpdatesRecyclerView.scrollToPosition(0);
                if (isOutdated() && !mSwipeRefreshLayout.isRefreshing()) {
                    mSwipeRefreshLayout.setRefreshing(true);
                    getUpdatesInformation();
                }
            }
        });

        toolbar.setNavigationOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                //pops up to main screen
                if (getFragmentManager() != null) {
                    int count = getFragmentManager().getBackStackEntryCount();
                    for (int i = 1; i < count; i++) {
                        if(getFragmentManager()!=null)
                            getFragmentManager().popBackStackImmediate();
                    }
                }
//                MainActivity activity = (MainActivity) getActivity();

//                if(activity != null){activity.clearBackStack();};

//                getFragmentManager().popBackStackImmediate(MainActivity.PROFILE_OR_EVENT_NAME, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            }
        });

        toolbar.inflateMenu(R.menu.menu_fragment_updates);
        View chatActionView = toolbar.getMenu().findItem(R.id.menu_chat).getActionView();

        toolbar.setNavigationIcon(R.drawable.ic_action_navigation_arrow_back_inverted);

        mNotificationIndicator = chatActionView.findViewById(R.id.notification);
        vNotificationCounter = (TextView) chatActionView.findViewById(R.id.notification_count);

        chatActionView.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                MainActivity activity = (MainActivity) getActivity();
                if (activity != null) {
                    activity.addFragmentToContainer(RoomsActivityFragment.getInstance(), RoomsActivityFragment.TAG);
                }
            }
        });

        LinearLayoutManager llm = new LinearLayoutManager(getActivity());
        llm.setOrientation(LinearLayoutManager.VERTICAL);
        mUpdatesRecyclerView.setLayoutManager(llm);
        mUpdatesRecyclerView.setHasFixedSize(true);

        mUpdatesAdapter.setOnLoadMore(new LoadMoreViewHolder.OnLoadMore() {
            @Override
            public void loadMore() {
                if (mCanLoadMore && !mSwipeRefreshLayout.isRefreshing() && !mLoadingMore) {
                    loadMoreUpdates();
                }
            }
        });

        mUpdatesAdapter.setOnRead(new UpdatesAdapter.OnRead() {
            @Override
            public void onOpened(Update update, String postId) {
                markRead((MainActivity) getActivity(), update, postId);
            }

            @Override
            public void onMarkAll() {
                markAllRead();
            }
        });

        mUpdatesAdapter.setRequestManager(Glide.with(this));

        mSwipeRefreshLayout.setOnRefreshListener(new SwipeRefreshLayout.OnRefreshListener() {
            @Override
            public void onRefresh() {
                getUpdatesInformation();
            }
        });


        mUpdatesRecyclerView.setAdapter(mUpdatesAdapter);

        mEmptyView = rootView.findViewById(R.id.empty_view);
        Button emptyButton = (Button)mEmptyView.findViewById(R.id.empty_view_button);
        emptyButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                final MainActivity mainActivity = (MainActivity)getActivity();
                Handler handler = new Handler();

                mainActivity.getSupportFragmentManager().popBackStack();
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        mainActivity.openDrawer();
                    }
                },600);
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        mainActivity.selectDrawerItem(MainActivity.FRAGMENT_INDEXES.FIND_FRIENDS);
                    }
                },1200);
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        mainActivity.closeDrawer();
                    }
                },1600);

            }
        });


        return rootView;
    }

    @Override
    public void onResume() {
        super.onResume();

        NotificationsCounterSingleton singleton = NotificationsCounterSingleton.getInstance();
        mNotificationIndicator.setVisibility(singleton.hasMessage() ? View.VISIBLE : View.GONE);
        int count = singleton.getNumMessages();
        vNotificationCounter.setText(count < 100 ? count + "" : "+");

        mChatSubscription = NewMessageBus
                .getInstance()
                .getObservable()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(mNewMessageSubscriber);

        if (getFragmentState() == FragmentState.NEEDS_UPDATING || isOutdated()) {
            mSwipeRefreshLayout.post(new Runnable() {
                @Override
                public void run() {
                    mSwipeRefreshLayout.setRefreshing(true);
                }
            });

            getUpdatesInformation();
        } else {
            if (mRecentUpdates.isEmpty() && mOldUpdates.isEmpty()) {
                if (mEmptyView.getVisibility() == View.GONE) {
                    showEmptyView(true);
                }
            }
        }
    }

    /** Otherwise the list keeps its place and the pages it has. */
    private boolean isOutdated() {
        NotificationsCounterSingleton counter = NotificationsCounterSingleton.getInstance();
        return counter.updatesNeedsRefreshing() && counter.getNumOfNewActivities() > mKnownUnread;
    }

    private void showEmptyView(boolean show) {
        if(show) {
            mEmptyView.setVisibility(View.VISIBLE);
            //mSwipeRefreshLayout.setVisibility(View.GONE);
        }else{
            mEmptyView.setVisibility(View.GONE);
            //mSwipeRefreshLayout.setVisibility(View.VISIBLE);
        }
    }



    @Override
    public void onPause() {
        super.onPause();
        if (mChatSubscription != null) {
            mChatSubscription.dispose();
        }

        mAppBarLayout.setExpanded(true, false);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mUpdatesAdapter.setRequestManager(null);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        mCountSubscription.dispose();
        mKnownUnread = -1;
        mAskedForCount = false;
    }

    /** Also for one that was opened from its banner. */
    public void markRead(final MainActivity activity, final Update opened, final String postId) {
        final String id = opened.getActionID();
        if (activity == null || opened.isRead() || id.isEmpty()) return;

        new LSDKActivity(activity).markActivityRead(id, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                // It stays unread, to be opened once more
            }

            @Override
            public void onResponse(Call call, Response response) {
                response.close();
                // 404: it was deleted
                if (!response.isSuccessful() && response.code() != 404) return;
                activity.runOnUiThread(() -> {
                    for (Update update : loadedUpdates()) {
                        if (!update.getActionID().equals(id) && (postId == null || !update.isReadWithPost(postId))) continue;
                        // The server doesn't count likes of comments
                        boolean counted = !update.isRead() && update.getUpdateType() != Update.UpdateType.LIKED_COMMENT;
                        if (counted && mKnownUnread > 0) mKnownUnread--;
                        update.markRead();
                    }
                    opened.markRead();
                    if (mUpdatesAdapter != null) mUpdatesAdapter.notifyDataSetChanged();
                    askForCount();
                });
            }
        });
    }

    private void markAllRead() {
        final MainActivity activity = (MainActivity) getActivity();
        if (activity == null || mMarkingAll) return;

        mMarkingAll = true;
        // One that arrives while the server answers stays unread
        final List<Update> updates = loadedUpdates();
        new LSDKActivity(activity).markAllActivitiesRead(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                mMarkingAll = false;
                showBadConnectiontToast();
            }

            @Override
            public void onResponse(Call call, Response response) {
                response.close();
                mMarkingAll = false;
                if (!response.isSuccessful()) {
                    showServerErrorToast();
                    return;
                }
                activity.runOnUiThread(() -> {
                    for (Update update : updates) update.markRead();
                    if (mKnownUnread > 0) mKnownUnread = 0;
                    mUpdatesAdapter.notifyDataSetChanged();
                    askForCount();
                });
            }
        });
    }

    private List<Update> loadedUpdates() {
        List<Update> updates = new ArrayList<>(mRecentUpdates);
        updates.addAll(mOldUpdates);
        return updates;
    }

    /** The server only says how many are unread when it is asked. MainActivity hears the answer. */
    private static void askForCount() {
        TaptSocket socket = TaptSocket.getInstance();
        if (socket != null) socket.emit(API_Methods.VERSION + ":badge");
    }

    private void getUpdatesInformation() {
        if (getActivity() == null || getFragmentState() == FragmentState.LOADING_DATA) return;

        setFragmentState(FragmentState.LOADING_DATA);

        new LSDKActivity(getActivity()).getActivities(-1, 50, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                setFragmentState(FragmentState.FINISHED_UPDATING);
                showBadConnectiontToast();
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        JSONObject obj = new JSONObject(response.body().string());

                        JSONArray activities = obj.getJSONArray("activities");

                        // Log.i(TAG, "onResponse: " + obj.toString(4));

                        final ArrayList<Update> oldItems = new ArrayList<>();
                        final ArrayList<Update> newItems = new ArrayList<>();

                        Update update;
                        //iterate through array of activities
                        for (int i = activities.length() - 1; i >= 0; i--) {
                            try {
                                update = new Update(activities.getJSONObject(i));
                                if (update.isRead()) oldItems.add(update); //if read, it's old
                                else newItems.add(update); //else recent
                            } catch (JSONException e) {
                                e.printStackTrace();
                            }
                        }


                        final MainActivity activity = (MainActivity) getActivity();
                        if (activity != null) {

                            mSkip = obj.getInt("skip");

                            //no more information to load
                            if (mSkip <= 0) {
                                mCanLoadMore = false;
                                mUpdatesAdapter.setFooterState(LoadMoreViewHolder.STATE_END);
                            } else {
                                mCanLoadMore = true;
                                mUpdatesAdapter.setFooterState(LoadMoreViewHolder.STATE_LOADING);
                            }

                            mSkip -= 50;

                            activity.runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    NotificationsCounterSingleton.getInstance().setUpdatesNeedsRefreshing(false);
                                    mKnownUnread = NotificationsCounterSingleton.getInstance().getNumOfNewActivities();
                                    mAskedForCount = true;
                                    askForCount();

                                    mHandler.post(new Runnable() {
                                        @Override
                                        public void run() {

                                            mOldUpdates.clear();
                                            mOldUpdates.addAll(oldItems);

                                            mRecentUpdates.clear();
                                            mRecentUpdates.addAll(newItems);

                                            mUpdatesAdapter.notifyDataSetChanged();

                                            if (mRecentUpdates.size() + mOldUpdates.size() == 0) {
                                                if (mEmptyView.getVisibility() == View.GONE)
                                                    showEmptyView(true);
                                            } else {
                                                if (mEmptyView.getVisibility() == View.VISIBLE)
                                                    showEmptyView(false);
                                            }
                                        }
                                    });

                                    mSwipeRefreshLayout.setRefreshing(false);
                                }
                            });
                        }
                    } catch (JSONException e) {
                        e.printStackTrace();
                        showServerErrorToast();
                    }
                } else {
                    showServerErrorToast();
                    Log.e(TAG, "onResponse: " + response.body().string());
                }

                setFragmentState(FragmentState.FINISHED_UPDATING);
            }
        });
    }



    private boolean mLoadingMore = false;

    private void loadMoreUpdates() {
        if (getActivity() == null) return;

        mLoadingMore = true;

        int limit = 50;

        int skip = mSkip;

        if (skip < 0) {
            limit += skip;
            skip = 0;
        }

        final int skip1 = skip;
        new LSDKActivity(getActivity()).getActivities(skip1, limit, new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                if (getActivity() != null) {
                    getActivity().runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Utils.showBadConnectionToast(getActivity());
                        }
                    });
                }
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        JSONObject obj = new JSONObject(response.body().string());

                        JSONArray activities = obj.getJSONArray("activities");

                        // Log.i(TAG, "onResponse: " + obj.toString(4));

                        final ArrayList<Update> oldItems = new ArrayList<>();
                        final ArrayList<Update> newItems = new ArrayList<>();

                        Update update;
                        //iterate through array of activities
                        for (int i = activities.length() - 1; i >= 0; i--) {
                            try {
                                update = new Update(activities.getJSONObject(i));
                                if (update.isRead()) oldItems.add(update); //if read, it's old
                                else newItems.add(update); //else recent
                            } catch (JSONException e) {
                                e.printStackTrace();
                            }
                        }


                        final MainActivity activity = (MainActivity) getActivity();
                        if (activity != null) {
                            //no more information to load
                            if (skip1 <= 0) {
                                mCanLoadMore = false;
                                mUpdatesAdapter.setFooterState(LoadMoreViewHolder.STATE_END);
                            }

                            mSkip -= 50;

                            activity.runOnUiThread(new Runnable() {
                                @Override
                                public void run() {

                                    mHandler.post(new Runnable() {
                                        @Override
                                        public void run() {
                                            mOldUpdates.addAll(oldItems);
                                            mRecentUpdates.addAll(newItems);
                                            mUpdatesAdapter.notifyDataSetChanged();
                                        }
                                    });

                                    mSwipeRefreshLayout.setRefreshing(false);
                                }
                            });
                        }
                    } catch (JSONException e) {
                        e.printStackTrace();
                        if (getActivity() != null) {
                            getActivity().runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    Utils.showServerErrorToast(getActivity());
                                }
                            });
                        }
                    }
                } else {
                    Log.i(TAG, "onResponseError: " + response.body().string());
                    if (getActivity() != null) {
                        getActivity().runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                Utils.showServerErrorToast(getActivity());
                            }
                        });
                    }
                }
                mLoadingMore = false;
            }
        });
    }


    private void showServerErrorToast() {
        if (getActivity() == null) return;
        getActivity().runOnUiThread(new Runnable() {
            @Override
            public void run() {
                mSwipeRefreshLayout.setRefreshing(false);
                Utils.showServerErrorToast(getActivity());
            }
        });
    }

    private void showBadConnectiontToast() {
        if (getActivity() == null) return;
        getActivity().runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Utils.showBadConnectionToast(getActivity());
                mSwipeRefreshLayout.setRefreshing(false);
            }
        });
    }


    public void addItemToRecents(final Update update) {
        if (getFragmentState() == FragmentState.FINISHED_UPDATING && !mSwipeRefreshLayout.isRefreshing()) {
            if (mKnownUnread >= 0) mKnownUnread++;
            mHandler.post(new Runnable() {
                @Override
                public void run() {
                    if (mRecentUpdates.isEmpty()) {
                        mRecentUpdates.add(update);
                        mUpdatesAdapter.notifyDataSetChanged();
                    } else {
                        mRecentUpdates.add(0, update);
                        mUpdatesAdapter.notifyItemInserted(1);
                    }
                    if (mEmptyView.getVisibility() == View.VISIBLE) {
                        showEmptyView(false);
                    }
                }
            });
        }
    }

    @Override
    public void resetFragment() {
        mUpdatesRecyclerView.scrollToPosition(0);
    }

    private Disposable mCountSubscription;
    private Disposable mChatSubscription;
    private Consumer<NewMessageEvent> mNewMessageSubscriber = new Consumer<NewMessageEvent>() {
        @Override
        public void accept(NewMessageEvent event) {
            int count = NotificationsCounterSingleton.getInstance().getNumMessages();
            mNotificationIndicator.setVisibility(event.hasNewMessage() ? View.VISIBLE : View.GONE);
            vNotificationCounter.setText(count < 100 ? count + "" : "+");

        }
    };

}
