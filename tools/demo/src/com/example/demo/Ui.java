package com.example.demo;
import android.app.Activity; import android.graphics.*; import android.graphics.drawable.*; import android.view.*; import android.widget.*;
class Ui {
  final Activity a; final float d;
  Ui(Activity a) { this.a = a; d = a.getResources().getDisplayMetrics().density; }
  int px(float dp) { return Math.round(dp * d); }
  GradientDrawable round(int color, float radius) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(px(radius)); return g; }
  TextView text(String s, float size, int color, boolean bold) { TextView t = new TextView(a); t.setText(s); t.setTextSize(size); t.setTextColor(color); if (bold) t.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false)); return t; }
  LinearLayout box(boolean vertical) { LinearLayout l = new LinearLayout(a); l.setOrientation(vertical ? 1 : 0); return l; }
  LinearLayout.LayoutParams size(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }
  LinearLayout.LayoutParams gap(LinearLayout.LayoutParams p, float l, float t, float r, float b) { p.setMargins(px(l), px(t), px(r), px(b)); return p; }
  TextView button(String s, int bg, int fg, float size) { TextView b = text(s, size, fg, true); b.setGravity(Gravity.CENTER); b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x44ffffff), round(bg, 99), null)); b.setPadding(px(14), px(9), px(14), px(9)); b.setClickable(true); b.setFocusable(true);
    b.setAccessibilityDelegate(new View.AccessibilityDelegate() { public void onInitializeAccessibilityNodeInfo(View v, android.view.accessibility.AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(v, i); i.setClassName("android.widget.Button"); } }); return b; }
  void bars(int color, boolean light) { Window w = a.getWindow(); w.getDecorView(); w.setStatusBarColor(color); w.setNavigationBarColor(Color.WHITE); w.getInsetsController().setSystemBarsAppearance(light ? 24 : 16, 24); }
}
