package com.ecopulse.app.ui.onboarding;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.recyclerview.widget.RecyclerView;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ItemOnboardingBinding;

/** The three introduction pages. */
class OnboardingAdapter extends RecyclerView.Adapter<OnboardingAdapter.Holder> {

    private static final class Page {
        @DrawableRes final int first;
        @DrawableRes final int second;
        @StringRes final int overline;
        @StringRes final int title;
        @StringRes final int body;

        Page(int first, int second, int overline, int title, int body) {
            this.first = first;
            this.second = second;
            this.overline = overline;
            this.title = title;
            this.body = body;
        }
    }

    private final Page[] pages = {
            new Page(R.drawable.ic_ds_air, R.drawable.ic_ds_water, R.string.onboarding_monitor_overline,
                    R.string.onboarding_monitor_title, R.string.onboarding_monitor_body),
            new Page(R.drawable.ic_ds_alerts, R.drawable.ic_ds_plantation, R.string.onboarding_act_overline,
                    R.string.onboarding_act_title, R.string.onboarding_act_body),
            new Page(R.drawable.ic_ds_report, R.drawable.ic_ds_map, R.string.onboarding_report_overline,
                    R.string.onboarding_report_title, R.string.onboarding_report_body)};

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemOnboardingBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        Page page = pages[position];
        holder.binding.iconFirst.setImageResource(page.first);
        holder.binding.iconSecond.setImageResource(page.second);
        holder.binding.overline.setText(page.overline);
        holder.binding.title.setText(page.title);
        holder.binding.body.setText(page.body);
    }

    @Override
    public int getItemCount() {
        return pages.length;
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemOnboardingBinding binding;

        Holder(ItemOnboardingBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
