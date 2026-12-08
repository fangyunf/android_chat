package com.netease.yunxin.kit.contactkit.ui.normal.contact.adapter;

import android.content.Context;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.chad.library.adapter4.BaseQuickAdapter;
import com.chad.library.adapter4.viewholder.QuickViewHolder;
import com.netease.yunxin.kit.contactkit.ui.R;
import com.yaoxin.appbase.model.GroupInfoBean;

public class ShoprListAdapter extends BaseQuickAdapter<GroupInfoBean, QuickViewHolder> {

    public int opt_type = 0;

    @Override
    protected void onBindViewHolder(@NonNull QuickViewHolder quickViewHolder, int i, @Nullable GroupInfoBean infoBean) {
        ImageView iv = quickViewHolder.getView(R.id.shop_fragment_item_cell_shop_iv);
        TextView tv1 = quickViewHolder.getView(R.id.shop_fragment_item_cell_shop_name_tv);
        TextView tv2 = quickViewHolder.getView(R.id.shop_fragment_item_cell_shop_price_tv);
        if (infoBean == null) {
            return;
        }
        tv1.setText(infoBean.name);
        tv2.setText(infoBean.price1);
        tv2.setTextColor(0xFFF87860);

        int placeholder = R.mipmap.top_banner;
        if (!TextUtils.isEmpty(infoBean.remark)) {
            int resId = getContext().getResources()
                    .getIdentifier(infoBean.remark, "mipmap", getContext().getPackageName());
            if (resId != 0) {
                placeholder = resId;
            }
        }
        Glide.with(getContext())
                .load(infoBean.avatar)
                .placeholder(placeholder)
                .error(placeholder)
                .centerCrop()
                .into(iv);
    }

    @NonNull
    @Override
    protected QuickViewHolder onCreateViewHolder(@NonNull Context context, @NonNull ViewGroup viewGroup, int i) {
        return new QuickViewHolder(R.layout.shop_fragment_item_cell, viewGroup);
    }
}
