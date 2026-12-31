package com.example.demo;
import android.app.Activity; import android.graphics.*; import android.os.Bundle; import android.view.*; import android.widget.*; import java.util.*;
public class Shop extends Activity {
  static final String[][] ITEMS = {{"🍝","Spaghetti","1.90"},{"🍅","Tomatoes","2.10"},{"🥚","Eggs, 12","3.40"},{"🧀","Parmesan","3.80"},{"🍌","Bananas","1.30"},{"🥓","Bacon","4.20"},{"🌶️","Black pepper","1.50"},{"🥛","Milk","1.60"},{"🍞","Bread","2.20"},{"🍚","Rice","2.90"},{"🥑","Avocado","1.70"},{"🍗","Chicken","6.50"},{"🍎","Apples","2.40"},{"🥕","Carrots","1.10"}};
  final TreeSet<Integer> basket = new TreeSet<>(); Ui ui; TextView total, count; static final int GREEN = 0xff16844c, INK = 0xff12291d, SOFT = 0xff5f7268;
  public void onCreate(Bundle b) { super.onCreate(b); ui = new Ui(this); ui.bars(GREEN, false); shop(); }
  double sum() { double s = 0; for (int i : basket) s += Double.parseDouble(ITEMS[i][2]); return s; }
  String money(double v) { return String.format(Locale.US, "$%.2f", v); }
  LinearLayout header(String title, String line) { LinearLayout h = ui.box(true); h.setBackgroundColor(GREEN); h.setPadding(ui.px(20), ui.px(16), ui.px(20), ui.px(18)); h.addView(ui.text(title, 25, Color.WHITE, true)); h.addView(ui.text(line, 14.5f, 0xffcdeedd, false)); return h; }
  void shop() {
    LinearLayout root = ui.box(true); root.setBackgroundColor(0xfff3f8f5); root.setFitsSystemWindows(true); root.addView(header("FreshBasket", "Groceries at your door in 30 minutes"));
    ScrollView scroll = new ScrollView(this); LinearLayout list = ui.box(true); list.setPadding(ui.px(10), ui.px(10), ui.px(10), ui.px(10)); scroll.addView(list);
    for (int i = 0; i < ITEMS.length; i += 2) { LinearLayout row = ui.box(false); for (int k = i; k < i + 2; k++) row.addView(card(k), ui.gap(ui.size(0, -2, 1), 5, 4, 5, 4)); list.addView(row); }
    root.addView(scroll, ui.size(-1, 0, 1));
    LinearLayout bar = ui.box(false); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setBackgroundColor(Color.WHITE); bar.setElevation(ui.px(12)); bar.setPadding(ui.px(20), ui.px(12), ui.px(14), ui.px(12));
    LinearLayout left = ui.box(true); count = ui.text("", 14, SOFT, false); total = ui.text("", 22, INK, true); left.addView(count); left.addView(total); bar.addView(left, ui.size(0, -2, 1));
    TextView go = ui.button("View basket", GREEN, Color.WHITE, 17); go.setPadding(ui.px(26), ui.px(14), ui.px(26), ui.px(14)); go.setOnClickListener(v -> basket()); bar.addView(go); root.addView(bar); update(); setContentView(root);
  }
  void update() { count.setText(basket.size() == 1 ? "1 item" : basket.size() + " items"); total.setText(money(sum())); }
  View card(int i) {
    LinearLayout c = ui.box(true); c.setBackground(ui.round(Color.WHITE, 20)); c.setPadding(ui.px(10), ui.px(9), ui.px(10), ui.px(9)); TextView e = ui.text(ITEMS[i][0], 34, INK, false); e.setGravity(Gravity.CENTER); e.setBackground(ui.round(0xffeef6f1, 16)); e.setImportantForAccessibility(2); c.addView(e, ui.size(-1, ui.px(52), 0));
    c.addView(ui.text(ITEMS[i][1], 17, INK, true), ui.gap(ui.size(-1, -2, 0), 2, 5, 0, 0)); LinearLayout r = ui.box(false); r.setGravity(Gravity.CENTER_VERTICAL); r.addView(ui.text(money(Double.parseDouble(ITEMS[i][2])), 16, SOFT, false), ui.gap(ui.size(0, -2, 1), 2, 0, 0, 0));
    boolean in = basket.contains(i); TextView add = ui.button(in ? "Added" : "Add", in ? GREEN : 0xffdff3e8, in ? Color.WHITE : GREEN, 15); add.setContentDescription((in ? "Added " : "Add ") + ITEMS[i][1]);
    add.setOnClickListener(v -> { boolean now = basket.add(i) || !basket.remove(i); add.setText(now ? "Added" : "Add"); add.setTextColor(now ? Color.WHITE : GREEN); add.setBackground(ui.round(now ? GREEN : 0xffdff3e8, 99)); add.setContentDescription((now ? "Added " : "Add ") + ITEMS[i][1]); update();
      if (now) { e.setScaleX(1.45f); e.setScaleY(1.45f); e.animate().scaleX(1).scaleY(1).setDuration(420).start(); } }); r.addView(add); c.addView(r, ui.gap(ui.size(-1, -2, 0), 0, 1, 0, 0)); return c;
  }
  void basket() {
    LinearLayout root = ui.box(true); root.setBackgroundColor(0xfff3f8f5); root.setFitsSystemWindows(true); root.addView(header("Your basket", "Delivery to Home, today")); LinearLayout list = ui.box(true); list.setBackground(ui.round(Color.WHITE, 22)); list.setPadding(ui.px(18), ui.px(8), ui.px(18), ui.px(8));
    for (int i : basket) { LinearLayout r = ui.box(false); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(0, ui.px(9), 0, ui.px(9)); TextView e = ui.text(ITEMS[i][0], 28, INK, false); e.setImportantForAccessibility(2); r.addView(e); r.addView(ui.text(ITEMS[i][1], 18, INK, true), ui.gap(ui.size(0, -2, 1), 14, 0, 0, 0)); r.addView(ui.text(money(Double.parseDouble(ITEMS[i][2])), 17, SOFT, false)); list.addView(r); }
    ScrollView s = new ScrollView(this); LinearLayout in = ui.box(true); in.setPadding(ui.px(16), ui.px(16), ui.px(16), ui.px(16)); in.addView(list); LinearLayout t = ui.box(false); t.addView(ui.text("Total", 20, INK, true), ui.size(0, -2, 1)); t.addView(ui.text(money(sum()), 22, INK, true)); in.addView(t, ui.gap(ui.size(-1, -2, 0), 18, 18, 18, 0));
    TextView go = ui.button("Place order", GREEN, Color.WHITE, 19); go.setPadding(0, ui.px(17), 0, ui.px(17)); go.setOnClickListener(v -> done()); in.addView(go, ui.gap(ui.size(-1, -2, 0), 0, 22, 0, 0)); s.addView(in); root.addView(s, ui.size(-1, 0, 1)); setContentView(root);
  }
  void done() { LinearLayout root = ui.box(true); root.setGravity(Gravity.CENTER); root.setBackgroundColor(0xffeaf7f0); root.setFitsSystemWindows(true); TextView e = ui.text("🛵", 96, INK, false); e.setGravity(17); root.addView(e); TextView a = ui.text("Order placed!", 32, INK, true); a.setGravity(17); root.addView(a); TextView b = ui.text(basket.size() + " items, at your door in 30 minutes", 17, SOFT, false); b.setGravity(17); root.addView(b); ui.bars(0xffeaf7f0, true); setContentView(root); e.setTranslationX(-ui.px(260)); e.animate().translationX(0).setDuration(700).start(); }
  public void onBackPressed() { shop(); }
}
