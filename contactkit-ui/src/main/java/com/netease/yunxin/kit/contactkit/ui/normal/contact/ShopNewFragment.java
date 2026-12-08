// Copyright (c) 2022 NetEase, Inc. All rights reserved.
// Use of this source code is governed by a MIT license that can be
// found in the LICENSE file.

package com.netease.yunxin.kit.contactkit.ui.normal.contact;

import android.content.res.AssetManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;

import com.chad.library.adapter4.BaseQuickAdapter;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.netease.yunxin.kit.common.utils.SizeUtils;
import com.netease.yunxin.kit.contactkit.ui.R;
import com.netease.yunxin.kit.contactkit.ui.databinding.ShopNewFragmentBinding;
import com.netease.yunxin.kit.contactkit.ui.normal.contact.adapter.ShoprListAdapter;
import com.yaoxin.appbase.fragment.BaseFragment;
import com.yaoxin.appbase.model.GroupInfoBean;
import com.yaoxin.appbase.view.CommonGridSpacingItemDecoration;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 商城：Banner + shop_products.json（网络图优先，本地 shop_p_* 占位）
 */
public class ShopNewFragment extends BaseFragment {
    private ShopNewFragmentBinding binding;
    ShoprListAdapter adapter = new ShoprListAdapter();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = ShopNewFragmentBinding.inflate(inflater, container, false);

        GridLayoutManager gridLayoutManager = new GridLayoutManager(getContext(), 2);
        binding.shopNewFragmentRv.setLayoutManager(gridLayoutManager);
        CommonGridSpacingItemDecoration gridSpacingItemDecoration =
                new CommonGridSpacingItemDecoration(2, SizeUtils.dp2px(10), false);
        binding.shopNewFragmentRv.addItemDecoration(gridSpacingItemDecoration);

        List<GroupInfoBean> data = loadShopProducts();
        adapter.setItems(data);
        binding.shopNewFragmentRv.setAdapter(adapter);
        adapter.setOnItemClickListener(new BaseQuickAdapter.OnItemClickListener<GroupInfoBean>() {
            @Override
            public void onClick(@NonNull BaseQuickAdapter<GroupInfoBean, ?> baseQuickAdapter, @NonNull View view, int i) {
                Map map = new HashMap();
                map.put("data", new Gson().toJson(adapter.getItem(i)));
                SubmitOrderActivity.start(SubmitOrderActivity.class, requireActivity(), map);
            }
        });
        return binding.getRoot();
    }

    private List<GroupInfoBean> loadShopProducts() {
        List<GroupInfoBean> data = new ArrayList<>();
        try {
            AssetManager am = requireContext().getAssets();
            InputStream is = am.open("shop_products.json");
            BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            reader.close();
            Type type = new TypeToken<List<ShopProduct>>() {}.getType();
            List<ShopProduct> products = new Gson().fromJson(sb.toString(), type);
            if (products != null) {
                for (ShopProduct p : products) {
                    GroupInfoBean bean = new GroupInfoBean();
                    bean.name = p.name;
                    bean.price1 = p.price;
                    bean.avatar = p.image;
                    // localImage 名写入备注，适配器可作占位
                    bean.remark = p.localImage;
                    data.add(bean);
                }
            }
        } catch (Exception ignored) {
        }
        if (data.isEmpty()) {
            // 兜底：本地占位图
            String[] locals = {
                    "shop_p_tee", "shop_p_mug", "shop_p_speaker", "shop_p_watch",
                    "shop_p_bottle", "shop_p_towel", "shop_p_fryer", "shop_p_snack"
            };
            String[] names = {
                    "连讯舒适T恤", "陶瓷马克杯", "便携蓝牙音箱", "简约石英表",
                    "保温随行杯", "纯棉面巾套装", "空气炸锅", "轻食饼干礼盒"
            };
            String[] prices = {"¥99", "¥49", "¥199", "¥399", "¥89", "¥39", "¥299", "¥68"};
            for (int i = 0; i < locals.length; i++) {
                GroupInfoBean bean = new GroupInfoBean();
                bean.name = names[i];
                bean.price1 = prices[i];
                bean.remark = locals[i];
                int resId = requireContext().getResources()
                        .getIdentifier(locals[i], "mipmap", requireContext().getPackageName());
                if (resId == 0) {
                    resId = R.mipmap.top_banner;
                }
                bean.avatar = "android.resource://" + requireContext().getPackageName() + "/" + resId;
                data.add(bean);
            }
        }
        return data;
    }

    private static class ShopProduct {
        String localImage;
        String name;
        String tag;
        String price;
        String image;
    }

    @Override
    public void onPause() {
        super.onPause();
    }
}
