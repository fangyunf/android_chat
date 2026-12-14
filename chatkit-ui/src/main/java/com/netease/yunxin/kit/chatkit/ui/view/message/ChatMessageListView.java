// Copyright (c) 2022 NetEase, Inc. All rights reserved.
// Use of this source code is governed by a MIT license that can be
// found in the LICENSE file.

package com.netease.yunxin.kit.chatkit.ui.view.message;

import static com.netease.yunxin.kit.chatkit.ui.ChatKitUIConstant.KEY_MAP_FOR_MESSAGE;
import static com.netease.yunxin.kit.chatkit.ui.view.input.ActionConstants.PAYLOAD_SELECT_STATUS;

import android.annotation.SuppressLint;
import android.content.Context;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.netease.nimlib.sdk.msg.model.AttachmentProgress;
import com.netease.nimlib.sdk.msg.model.IMMessage;
import com.netease.nimlib.sdk.msg.model.MsgPinOption;
import com.netease.nimlib.sdk.team.model.Team;
import com.netease.yunxin.kit.chatkit.model.IMMessageInfo;
import com.netease.yunxin.kit.chatkit.ui.ChatKitClient;
import com.netease.yunxin.kit.chatkit.ui.IChatFactory;
import com.netease.yunxin.kit.chatkit.ui.factory.ChatPopActionFactory;
import com.netease.yunxin.kit.chatkit.ui.interfaces.IMessageData;
import com.netease.yunxin.kit.chatkit.ui.interfaces.IMessageItemClickListener;
import com.netease.yunxin.kit.chatkit.ui.interfaces.IMessageLoadHandler;
import com.netease.yunxin.kit.chatkit.ui.interfaces.IMessageReader;
import com.netease.yunxin.kit.chatkit.ui.model.ChatMessageBean;
import com.netease.yunxin.kit.chatkit.ui.view.message.adapter.ChatMessageAdapter;
import com.netease.yunxin.kit.chatkit.ui.view.popmenu.IChatPopMenu;
import com.netease.yunxin.kit.chatkit.ui.view.popmenu.IChatPopMenuClickListener;
import com.netease.yunxin.kit.common.utils.BarUtils;
import com.netease.yunxin.kit.corekit.im.model.UserInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** recycler view for show message */
public class ChatMessageListView extends RecyclerView implements IMessageData {

  private final String TAG = "ChatMessageListView";
  private IMessageItemClickListener itemClickListener;

  private ChatMessageAdapter messageAdapter;

  private IMessageLoadHandler loadHandler;

  private IMessageReader messageReader;

  private OnListViewEventListener onListViewEventListener;
  private GestureDetector gestureDetector;
  private boolean isScroll = false;
  private boolean isStartScroll = false;

  private boolean hasMoreForwardMessages;

  private boolean hasMoreNewerMessages;

  // 「回到最新消息」按钮状态
  private static final int SHOW_DISTANCE_DP = 120;
  private static final int HIDE_DISTANCE_DP = 40;
  private boolean backToLatestVisible = false;
  private int unseenMessageCount = 0;
  private boolean userDrivenScroll = false;

  public ChatMessageListView(@NonNull Context context) {
    super(context);
    initView(null);
  }

  public ChatMessageListView(@NonNull Context context, @Nullable AttributeSet attrs) {
    super(context, attrs);
    initView(attrs);
  }

  public ChatMessageListView(
      @NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
    super(context, attrs, defStyleAttr);
    initView(attrs);
  }

  private void initView(AttributeSet attrs) {
    setFocusableInTouchMode(false);
    setFocusable(true);
    setClickable(true);
    initRecyclerView();
    gestureDetector =
        new GestureDetector(
            getContext(),
            new GestureDetector.SimpleOnGestureListener() {
              @Override
              public boolean onSingleTapUp(MotionEvent e) {
                if (!isScroll) {
                  if (onListViewEventListener != null) {
                    onListViewEventListener.onListViewStartScroll();
                  }
                  isScroll = true;
                }
                return true;
              }

              @Override
              public boolean onScroll(
                  MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
                // 用户真实手势滑动：标记为用户驱动，确保 onScrolled 里更新按钮状态
                userDrivenScroll = true;
                if (!isScroll) {
                  if (onListViewEventListener != null) {
                    onListViewEventListener.onListViewStartScroll();
                  }
                  isScroll = true;
                  isStartScroll = true;

                }
                return true;
              }
            });
  }

  private void initRecyclerView() {
    LinearLayoutManager layoutManager = new LinearLayoutManager(getContext());
    layoutManager.setStackFromEnd(true);
    setLayoutManager(layoutManager);
    setItemAnimator(null);
    messageAdapter = new ChatMessageAdapter();
    setAdapter(messageAdapter);
    addOnScrollListener(
        new RecyclerView.OnScrollListener() {
          @Override
          public void onScrollStateChanged(@NonNull RecyclerView rv, int newState) {
            if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
              userDrivenScroll = true;
            }
            if (newState == RecyclerView.SCROLL_STATE_IDLE) {
              userDrivenScroll = false;
              // 用户手势停下来后，若已到底部则清掉未读并隐藏按钮
              if (distanceFromBottom() <= dp(HIDE_DISTANCE_DP)) {
                resetBackToLatest();
              }
            }
          }

          @Override
          public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
            if (!userDrivenScroll) {
              return;
            }
            int distance = distanceFromBottom();
            if (!backToLatestVisible && distance > dp(SHOW_DISTANCE_DP)) {
              setBackToLatestVisible(true);
            } else if (backToLatestVisible && distance <= dp(HIDE_DISTANCE_DP)) {
              resetBackToLatest();
            }
          }
        });
  }

  /**
   * 当前内容底部距视口底部的像素距离，0 表示贴底。
   * 注意区分「尚未布局」和「最后一条已滚出屏幕被回收」：
   * 后者说明用户已明显离开底部，必须返回大距离，按钮才会显示。
   */
  private int distanceFromBottom() {
    LinearLayoutManager lm = (LinearLayoutManager) getLayoutManager();
    if (lm == null || messageAdapter == null || messageAdapter.getItemCount() == 0) {
      return 0;
    }
    int itemCount = messageAdapter.getItemCount();
    int firstVisible = lm.findFirstVisibleItemPosition();
    // 列表尚未布局：视为贴底，避免刚进聊天按钮闪现
    if (firstVisible == RecyclerView.NO_POSITION) {
      return 0;
    }
    int lastCompletelyVisible = lm.findLastCompletelyVisibleItemPosition();
    // 最后一条完全可见 → 贴底
    if (lastCompletelyVisible >= itemCount - 1) {
      return 0;
    }
    View lastChild = lm.findViewByPosition(itemCount - 1);
    if (lastChild != null) {
      // 最后一条部分可见：视口底部到它底边的距离
      return Math.max(0, getHeight() - getPaddingBottom() - lastChild.getBottom());
    }
    // 最后一条已滚出屏幕（被回收）→ 离底部很远
    return Integer.MAX_VALUE;
  }

  private int dp(int value) {
    return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
  }

  private void setBackToLatestVisible(boolean visible) {
    if (backToLatestVisible == visible) {
      return;
    }
    backToLatestVisible = visible;
    if (onListViewEventListener != null) {
      onListViewEventListener.onBackToLatestVisibilityChanged(visible);
    }
  }

  private void resetBackToLatest() {
    unseenMessageCount = 0;
    if (onListViewEventListener != null) {
      onListViewEventListener.onUnreadCountChanged(0);
    }
    setBackToLatestVisible(false);
  }

  /** 记录消息新到达：贴底则保持隐藏，否则显示按钮并累加未读。 */
  private void onNewMessageArrived(int count) {
    if (count <= 0) {
      return;
    }
    if (distanceFromBottom() <= dp(HIDE_DISTANCE_DP)) {
      // 用户还在最新消息处：保持贴底，不闪按钮（随后由 scrollToEnd 完成贴底）
      return;
    }
    unseenMessageCount += count;
    if (onListViewEventListener != null) {
      onListViewEventListener.onUnreadCountChanged(unseenMessageCount);
    }
    setBackToLatestVisible(true);
  }

  /** 强制滚动到最新消息（忽略 isStartScroll），供按钮点击和贴底收消息使用。 */
  private void scrollToEndForce() {
    if (messageAdapter != null) {
      int itemCount = messageAdapter.getItemCount();
      if (itemCount > 0) {
        scrollToPosition(itemCount - 1);
      }
    }
  }

  /** 点击「回到最新消息」按钮。 */
  public void scrollToLatest() {
    scrollToEndForce();
    resetBackToLatest();
  }

  //设置列表RecyclerView的数据加载停靠位置
  public void setStackFromEnd(boolean stackFromEnd) {
    LinearLayoutManager layoutManager = (LinearLayoutManager) getLayoutManager();
    if (layoutManager != null) {
      layoutManager.setStackFromEnd(stackFromEnd);
    }
  }

  /**
   * should set before add data
   *
   * @param viewHolderFactory your factory
   */
  public void setViewHolderFactory(IChatFactory viewHolderFactory) {
    if (viewHolderFactory == null) {
      return;
    }
    if (messageAdapter != null) {
      messageAdapter.setViewHolderFactory(viewHolderFactory);
    }
  }

  public void setOnListViewEventListener(OnListViewEventListener onListViewEventListener) {
    this.onListViewEventListener = onListViewEventListener;
  }

  public IMessageItemClickListener getItemClickListener() {
    return itemClickListener;
  }

  public void setItemClickListener(IMessageItemClickListener itemClickListener) {
    this.itemClickListener = itemClickListener;
    if (messageAdapter != null) {
      messageAdapter.setItemClickListener(itemClickListener);
    }
  }

  public void setPopActionListener(IChatPopMenuClickListener listener) {
    ChatPopActionFactory.getInstance().setActionListener(listener);
  }

  public void setChatPopMenu(IChatPopMenu popAction) {
    ChatPopActionFactory.getInstance().setChatPopMenu(popAction);
  }

  public void setMessageReader(IMessageReader messageReader) {
    this.messageReader = messageReader;
    if (messageAdapter != null) {
      messageAdapter.setMessageReader(messageReader);
    }
  }

  public ChatMessageAdapter getMessageAdapter() {
    return messageAdapter;
  }

  @Override
  public void clearMessageList() {
    messageAdapter.clearMessageList();
  }

  @Override
  public void addMessageListForward(List<ChatMessageBean> messageList) {
    if (messageAdapter != null) {
      messageAdapter.forwardMessages(messageList);
    }
  }

  public void setMessageProperties(MessageProperties messageProperties) {
    if (messageAdapter != null) {
      messageAdapter.setMessageProperties(messageProperties);
    }
  }

  @Override
  public void appendMessageList(List<ChatMessageBean> messageList) {
    appendMessageList(messageList, true);
  }

  @Override
  public void appendMessageList(List<ChatMessageBean> messageList, boolean needToScrollEnd) {
    if (messageAdapter != null) {
      if (needToScrollEnd) {
        onNewMessageArrived(messageList == null ? 0 : messageList.size());
      }
      messageAdapter.appendMessages(messageList);
      if (needToScrollEnd) {
        scrollToEnd();
      }
    }
  }

  @Override
  public void appendMessage(ChatMessageBean message) {
    if (messageAdapter != null) {
      onNewMessageArrived(1);
      messageAdapter.appendMessage(message);
      scrollToEnd();
    }
  }

  @Override
  public void updateMessageStatus(ChatMessageBean message) {
    if (messageAdapter != null) {
      messageAdapter.updateMessageStatus(message);
    }
  }

  @Override
  public void updateMessage(ChatMessageBean message, Object payload) {
    if (messageAdapter != null) {
      messageAdapter.updateMessage(message, payload);
    }
  }

  @Override
  public void updateMessage(IMMessage message, Object payload) {
    if (messageAdapter != null && message != null) {
      String uuid = message.getUuid();
      ChatMessageBean messageBean = messageAdapter.searchMessage(uuid);
      messageBean.setMessageData(new IMMessageInfo(message));
      messageAdapter.updateMessage(messageBean, payload);
    }
  }

  public void updateUserInfo(List<UserInfo> userInfoList) {
    if (messageAdapter != null) {
      messageAdapter.updateUserInfo(userInfoList);
    }
  }

  public void notifyUserInfoChange(List<String> userInfoList) {
    if (messageAdapter != null) {
      messageAdapter.notifyUserInfoChange(userInfoList);
    }
  }

  @Override
  public void revokeMessage(ChatMessageBean message) {
    if (messageAdapter != null) {
      messageAdapter.revokeMessage(message);
    }
  }

  @Override
  public void addPinMessage(String uuid, MsgPinOption pinOption) {
    if (messageAdapter != null) {
      messageAdapter.pinMsg(uuid, pinOption);
    }
  }

  public void updateMessagePin(Map<String, MsgPinOption> pinOptionMap) {
    if (messageAdapter != null) {
      messageAdapter.updateMessagePin(pinOptionMap);
    }
  }

  @Override
  public void removePinMessage(String uuid) {
    if (messageAdapter != null) {
      messageAdapter.removeMessagePin(uuid);
    }
  }

  @Override
  public void deleteMessage(ChatMessageBean message) {
    if (messageAdapter != null) {
      messageAdapter.removeMessage(message);
    }
  }

  @Override
  public void deleteMessage(List<ChatMessageBean> message) {
    if (messageAdapter != null && message != null && !message.isEmpty()) {
      for (ChatMessageBean msg : message) {
        messageAdapter.removeMessage(msg);
      }
    }
  }

  public void updateTeamInfo(Team teamInfo) {
    if (messageAdapter != null) {
      messageAdapter.setTeamInfo(teamInfo);
    }
  }

  public void setP2PReceipt(long receipt) {
    messageAdapter.setReceiptTime(receipt);
  }

  public void updateAttachmentProgress(AttachmentProgress progress) {
    messageAdapter.updateMessageProgress(progress);
  }

  public void setLoadHandler(IMessageLoadHandler loadHandler) {
    this.loadHandler = loadHandler;
  }

  public void scrollToEnd() {
    if (messageAdapter != null) {
      int itemCount = messageAdapter.getItemCount();
      if (itemCount > 0) {
        if (isStartScroll) {
          if (isRecyclerViewAtBottom()) {
            isStartScroll = false;
            post(() -> scrollToPosition(itemCount - 1));
          }
        } else {
          post(() -> scrollToPosition(itemCount - 1));
        }
      }
    }
  }
  private boolean isRecyclerViewAtBottom() {
    LinearLayoutManager layoutManager = (LinearLayoutManager) getLayoutManager();
    int lastVisiblePosition = layoutManager.findLastCompletelyVisibleItemPosition() + 1;
    int itemCount = getAdapter().getItemCount() - 1;
    return lastVisiblePosition >= itemCount;
  }

  public ChatMessageBean searchMessage(String messageId) {
    if (messageAdapter != null) {
      return messageAdapter.searchMessage(messageId);
    }
    return null;
  }

  public int searchMessagePosition(String messageId) {
    if (messageAdapter != null) {
      return messageAdapter.searchMessagePosition(messageId);
    }
    return -1;
  }

  @SuppressLint("ClickableViewAccessibility")
  @Override
  public boolean onTouchEvent(MotionEvent e) {
    gestureDetector.onTouchEvent(e);

    if (e.getAction() == MotionEvent.ACTION_CANCEL || e.getAction() == MotionEvent.ACTION_UP) {
      isScroll = false;
    }
    if (onListViewEventListener != null) {
      onListViewEventListener.onListViewTouched();
    }
    return super.onTouchEvent(e);
  }

  @Override
  protected void onSizeChanged(int w, int h, int oldw, int oldh) {
    if (Math.abs(oldh - h)
        > BarUtils.getStatusBarHeight(getContext()) + BarUtils.getNavBarHeight(getContext())) {
      if (hasMoreNewerMessages) {
        scrollBy(0, oldh - h);
      } else {
        scrollToEnd();
      }
    }
    super.onSizeChanged(w, h, oldw, oldh);
  }

  @Override
  public void onScrollStateChanged(int state) {
    super.onScrollStateChanged(state);
    if (state == RecyclerView.SCROLL_STATE_IDLE) {
      if (loadHandler != null && getLayoutManager() != null) {
        LinearLayoutManager layoutManager = (LinearLayoutManager) getLayoutManager();
        int firstPosition = layoutManager.findFirstCompletelyVisibleItemPosition();
        int lastPosition = layoutManager.findLastCompletelyVisibleItemPosition();
        if (firstPosition == 0 && hasMoreForwardMessages) {
          loadHandler.loadMoreForward(messageAdapter.getFirstMessage());
        } else if (isLastItemVisibleCompleted() && hasMoreNewerMessages) {
          loadHandler.loadMoreBackground(messageAdapter.getLastMessage());
        }
      }
      refreshTeamMessageReceipt();
    }
  }

  @Override
  public void setHasMoreNewerMessages(boolean hasMoreNewerMessages) {
    this.hasMoreNewerMessages = hasMoreNewerMessages;
  }

  @Override
  public void setHasMoreForwardMessages(boolean hasMoreForwardMessages) {
    this.hasMoreForwardMessages = hasMoreForwardMessages;
  }

  @Override
  public void setMultiSelect(boolean multiSelect) {
    if (messageAdapter != null) {
      messageAdapter.setMultiSelect(multiSelect);
    }
  }

  @Override
  public void updateMultiSelectMessage(List<ChatMessageBean> messages) {
    if (messageAdapter != null) {
      messageAdapter.reloadMessages(messages, PAYLOAD_SELECT_STATUS);
    }
  }

  @Override
  public void setMessageMode(int mode) {
    if (messageAdapter != null) {
      messageAdapter.setMessageMode(mode);
    }
  }

  @Override
  public boolean hasMoreNewerMessages() {
    return hasMoreNewerMessages;
  }

  @Override
  public boolean hasMoreForwardMessages() {
    return hasMoreForwardMessages;
  }

  public void refreshTeamMessageReceipt() {
    LinearLayoutManager layoutManager = (LinearLayoutManager) getLayoutManager();
    if (layoutManager != null && loadHandler != null) {
      int firstVisible = layoutManager.findFirstVisibleItemPosition();
      int lastVisible = layoutManager.findLastVisibleItemPosition();
      if (messageAdapter.getMessageList() == null || messageAdapter.getMessageList().isEmpty()) {
        return;
      }
      if (firstVisible < 0
          || lastVisible + 1 > messageAdapter.getMessageList().size()
          || firstVisible > lastVisible + 1) {
        return;
      }
      loadHandler.onVisibleItemChange(
          messageAdapter.getMessageList().subList(firstVisible, lastVisible + 1));
    }
  }

  public void scrollToMessage(String msgUuid) {
    if (messageAdapter != null) {
      int index = searchMessagePosition(msgUuid);
      if (index >= 0) {
        smoothScrollToPosition(index);
      }
    }
  }

  public void release() {
    if (ChatKitClient.getMessageMapProvider() != null) {
      ChatKitClient.getMessageMapProvider().releaseAllChatMap(KEY_MAP_FOR_MESSAGE);
    }
  }

  private boolean needScrollToBottom() {
    LinearLayoutManager linearLayoutManager = (LinearLayoutManager) getLayoutManager();
    if (linearLayoutManager == null) {
      return false;
    }
    int firstPosition = linearLayoutManager.findFirstVisibleItemPosition();
    int count = linearLayoutManager.getChildCount();
    return firstPosition + count >= linearLayoutManager.getItemCount() - 1 && !hasMoreNewerMessages;
  }

  private boolean isLastItemVisibleCompleted() {
    LinearLayoutManager linearLayoutManager = (LinearLayoutManager) getLayoutManager();
    if (linearLayoutManager == null) {
      return false;
    }
    int lastPosition = linearLayoutManager.findLastCompletelyVisibleItemPosition();
    int childCount = linearLayoutManager.getChildCount();
    int firstPosition = linearLayoutManager.findFirstVisibleItemPosition();
    return lastPosition >= firstPosition + childCount - 1;
  }

  public ArrayList<ChatMessageBean> filterMessagesByType(int typeValue) {
    ArrayList<ChatMessageBean> mediaMsgList = new ArrayList<>();
    for (ChatMessageBean msg : messageAdapter.getMessageList()) {
      if (msg.getViewType() == typeValue) {
        mediaMsgList.add(msg);
      }
    }
    return mediaMsgList;
  }

  public interface OnListViewEventListener {
    void onListViewStartScroll();

    void onListViewTouched();

    default void onBackToLatestVisibilityChanged(boolean visible) {}

    default void onUnreadCountChanged(int count) {}
  }
}
