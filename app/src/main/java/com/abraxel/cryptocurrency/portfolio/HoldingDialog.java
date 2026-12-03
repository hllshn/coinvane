package com.abraxel.cryptocurrency.portfolio;

import android.content.Context;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.FragmentActivity;

import com.abraxel.cryptocurrency.R;
import com.abraxel.cryptocurrency.Ui;
import com.abraxel.cryptocurrency.data.Coin;
import com.abraxel.cryptocurrency.data.Format;
import com.abraxel.cryptocurrency.data.Money;
import com.abraxel.cryptocurrency.data.Store;
import com.abraxel.cryptocurrency.databinding.DialogHoldingBinding;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointBackward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.text.DateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.TimeZone;

/**
 * Alım ekleme/düzenleme (adet, isteğe bağlı alış fiyatı, tarih). Her yeni alım ayrı kaydedilir; ortalama maliyet
 * alımlardan hesaplanır. Coin detayı ve Portföy kullanır.
 */
public final class HoldingDialog {
    private HoldingDialog() {
    }

    /**
     * Yeni alım ekler.
     *
     * @param priceUsd güncel fiyat (alış fiyatı önerisi); bilinmiyorsa NaN
     * @param onChanged kaydedildi
     */
    public static void show(FragmentActivity activity, String symbol, Money money, double priceUsd, Runnable onChanged) {
        show(activity, symbol, money, priceUsd, -1, onChanged);
    }

    /** index'teki alımı düzenler ya da siler. */
    public static void edit(FragmentActivity activity, String symbol, Money money, int index, Runnable onChanged) {
        show(activity, symbol, money, Double.NaN, index, onChanged);
    }

    /** Alım tarihi: takvimden seçilen gün UTC gece yarısı olarak saklanır, yine UTC ile gösterilir. */
    public static String date(Context context, long utcMs) {
        DateFormat f = DateFormat.getDateInstance(DateFormat.MEDIUM, Ui.locale(context));
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(utcMs));
    }

    private static void show(FragmentActivity activity, String symbol, Money money, double priceUsd, int index,
                             Runnable onChanged) {
        Holding holding = Store.holdings(activity).get(symbol);
        Holding.Lot existing = holding != null && index >= 0 && index < holding.lots.size() ? holding.lots.get(index) : null;
        DialogHoldingBinding d = DialogHoldingBinding.inflate(activity.getLayoutInflater());
        Ui.decimalInput(d.amount);
        Ui.decimalInput(d.cost);
        d.amountLayout.setSuffixText(Coin.base(symbol));
        d.costLayout.setSuffixText(money.code);
        long[] time = {MaterialDatePicker.todayInUtcMilliseconds()};
        if (existing != null) {
            d.amount.setText(Format.plain(existing.amount));
            if (existing.hasPrice()) d.cost.setText(Format.plain(money.convert(existing.priceUsd)));
            time[0] = existing.time; // 0: eski kayıt, tarih bilinmiyor
        } else if (!Double.isNaN(priceUsd)) {
            d.cost.setText(Format.plain(money.convert(priceUsd)));
        }
        d.date.setText(time[0] > 0 ? date(activity, time[0]) : "");
        Runnable pickDate = () -> {
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                    .setTitleText(R.string.holding_buy_date)
                    .setSelection(time[0] > 0 ? time[0] : MaterialDatePicker.todayInUtcMilliseconds())
                    .setCalendarConstraints(new CalendarConstraints.Builder()
                            .setValidator(DateValidatorPointBackward.now()).build())
                    .build();
            picker.addOnPositiveButtonClickListener(selection -> {
                time[0] = selection;
                d.date.setText(date(activity, selection));
            });
            picker.show(activity.getSupportFragmentManager(), "buy_date");
        };
        d.date.setOnClickListener(v -> pickDate.run());
        d.dateLayout.setEndIconOnClickListener(v -> pickDate.run());

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(activity)
                .setTitle(activity.getString(existing == null ? R.string.holding_add_coin : R.string.holding_edit_coin, Coin.base(symbol)))
                .setView(d.getRoot())
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null);
        if (existing != null) {
            builder.setNeutralButton(R.string.remove, (dlg, w) -> {
                Store.setHolding(activity, holding.replace(index, null));
                onChanged.run();
            });
        }
        AlertDialog dialog = builder.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double amount = Format.parse(String.valueOf(d.amount.getText()));
            String costText = String.valueOf(d.cost.getText()).trim();
            double cost = costText.isEmpty() ? 0 : Format.parse(costText);
            if (Double.isNaN(amount) || amount <= 0) {
                d.amountLayout.setError(activity.getString(R.string.invalid_number));
                return;
            }
            if (Double.isNaN(cost) || cost < 0) {
                d.costLayout.setError(activity.getString(R.string.invalid_number));
                return;
            }
            Holding.Lot lot = new Holding.Lot(amount, cost / money.rate, time[0]);
            if (existing != null) Store.setHolding(activity, holding.replace(index, lot));
            else if (holding != null) Store.setHolding(activity, holding.plus(lot));
            else Store.setHolding(activity, new Holding(symbol, Collections.singletonList(lot)));
            onChanged.run();
            dialog.dismiss();
        });
    }
}
