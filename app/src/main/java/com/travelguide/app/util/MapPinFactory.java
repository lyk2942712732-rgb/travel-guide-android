package com.travelguide.app.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import com.travelguide.app.model.PoiItem;

/**
 * Renders refined editorial cartography map pins colored by category and numbered for user markers.
 */
public class MapPinFactory {

    public static int getCategoryColor(String category) {
        if (PoiItem.CAT_ATTRACTION.equals(category)) {
            return Color.parseColor("#2B6E5B"); // Deep Forest Sage
        } else if (PoiItem.CAT_FOOD.equals(category)) {
            return Color.parseColor("#C85A32"); // Warm Terracotta
        } else if (PoiItem.CAT_HOTEL.equals(category)) {
            return Color.parseColor("#4A558C"); // Muted Slate Indigo
        }
        return Color.parseColor("#A66D1F"); // Ochre Amber
    }

    public static String getCategoryShortLabel(String category) {
        if (PoiItem.CAT_ATTRACTION.equals(category)) return "景";
        if (PoiItem.CAT_FOOD.equals(category)) return "食";
        if (PoiItem.CAT_HOTEL.equals(category)) return "宿";
        return "点";
    }

    public static Drawable createPoiPin(Context context, String category) {
        float d = context.getResources().getDisplayMetrics().density;
        int w = (int) (30 * d);
        int h = (int) (38 * d);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        int color = getCategoryColor(category);
        float cx = w / 2f;
        float r = 11.5f * d;
        float cy = 13.5f * d;

        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(Color.argb(45, 24, 26, 31));
        canvas.drawOval(cx - 5 * d, h - 4 * d, cx + 5 * d, h - 1 * d, shadow);

        Paint pin = new Paint(Paint.ANTI_ALIAS_FLAG);
        pin.setColor(color);
        canvas.drawCircle(cx, cy, r, pin);

        Path tail = new Path();
        tail.moveTo(cx - r * 0.68f, cy + r * 0.55f);
        tail.lineTo(cx, h - 3 * d);
        tail.lineTo(cx + r * 0.68f, cy + r * 0.55f);
        tail.close();
        canvas.drawPath(tail, pin);

        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setColor(Color.WHITE);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(1.8f * d);
        canvas.drawCircle(cx, cy, r - 0.9f * d, border);

        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(Color.WHITE);
        text.setTextSize(10f * d);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = text.getFontMetrics();
        canvas.drawText(getCategoryShortLabel(category), cx, cy - (fm.ascent + fm.descent) / 2f, text);

        return new BitmapDrawable(context.getResources(), bmp);
    }

    /**
     * Renders a named floating POI pill directly on the map instead of a single character icon.
     * When highlighted (user filtered to a specific category like 景点/餐饮/住宿), uses a vivid
     * category-colored pill with bold white text so nearby place names immediately pop out.
     */
    public static Drawable createNamedPoiPin(Context context, String category, String poiName, boolean highlighted) {
        float d = context.getResources().getDisplayMetrics().density;
        String label = poiName == null ? "" : poiName.trim();
        int p1 = label.indexOf('(');
        if (p1 > 1) label = label.substring(0, p1).trim();
        int p2 = label.indexOf('（');
        if (p2 > 1) label = label.substring(0, p2).trim();
        if (label.length() > 7) label = label.substring(0, 7) + "…";
        if (label.isEmpty()) label = getCategoryShortLabel(category);

        int catColor = getCategoryColor(category);

        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(highlighted ? Color.WHITE : Color.parseColor("#1C1F26"));
        textPaint.setTextSize((highlighted ? 11.5f : 10.5f) * d);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);

        float textW = textPaint.measureText(label);
        float dotR = highlighted ? 0f : 3.6f * d;
        float dotArea = highlighted ? 0f : (dotR * 2 + 5f * d);
        float padH = (highlighted ? 10f : 8f) * d;
        float pillH = (highlighted ? 26f : 23f) * d;
        float pillW = padH + dotArea + textW + padH;

        float margin = 4f * d;
        float tailH = 6f * d;
        int bmpW = (int) Math.ceil(pillW + margin * 2);
        int bmpH = (int) Math.ceil(pillH + tailH + margin * 2);

        Bitmap bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        float left = margin;
        float top = margin;
        float cx = bmpW / 2f;

        // Soft drop shadow
        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(Color.argb(highlighted ? 52 : 34, 24, 26, 31));
        RectF shadowRect = new RectF(left, top + 1.5f * d, left + pillW, top + pillH + 1.5f * d);
        canvas.drawRoundRect(shadowRect, pillH / 2f, pillH / 2f, shadow);

        // Background fill
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(highlighted ? catColor : Color.argb(245, 255, 255, 255));

        Path tail = new Path();
        tail.moveTo(cx - 5f * d, top + pillH - 1.5f * d);
        tail.lineTo(cx, top + pillH + tailH - 1f * d);
        tail.lineTo(cx + 5f * d, top + pillH - 1.5f * d);
        tail.close();
        canvas.drawPath(tail, bg);

        RectF pillRect = new RectF(left, top, left + pillW, top + pillH);
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, bg);

        // Crisp border
        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth((highlighted ? 1.6f : 1.1f) * d);
        stroke.setColor(highlighted ? Color.WHITE : catColor);
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, stroke);

        float cy = top + pillH / 2f;
        if (!highlighted) {
            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            dot.setColor(catColor);
            canvas.drawCircle(left + padH + dotR, cy, dotR, dot);
        }

        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float textX = left + padH + dotArea;
        float textY = cy - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(label, textX, textY, textPaint);

        return new BitmapDrawable(context.getResources(), bmp);
    }

    public static Drawable createUserMarkerPin(Context context, int orderNum, String category, boolean selected) {
        float d = context.getResources().getDisplayMetrics().density;
        int w = (int) (36 * d);
        int h = (int) (45 * d);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        int fillColor = selected ? Color.parseColor("#C85A32") : Color.parseColor("#8E94A0");
        float cx = w / 2f;
        float r = 13.5f * d;
        float cy = 15.5f * d;

        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(Color.argb(55, 24, 26, 31));
        canvas.drawOval(cx - 6 * d, h - 4 * d, cx + 6 * d, h - 1 * d, shadow);

        Paint outer = new Paint(Paint.ANTI_ALIAS_FLAG);
        outer.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy, r + 2.2f * d, outer);

        Paint pin = new Paint(Paint.ANTI_ALIAS_FLAG);
        pin.setColor(fillColor);
        canvas.drawCircle(cx, cy, r, pin);

        Path tail = new Path();
        tail.moveTo(cx - r * 0.68f, cy + r * 0.56f);
        tail.lineTo(cx, h - 3 * d);
        tail.lineTo(cx + r * 0.68f, cy + r * 0.56f);
        tail.close();
        canvas.drawPath(tail, pin);

        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(Color.WHITE);
        text.setTextSize(12f * d);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = text.getFontMetrics();
        canvas.drawText(String.valueOf(orderNum), cx, cy - (fm.ascent + fm.descent) / 2f, text);

        return new BitmapDrawable(context.getResources(), bmp);
    }

    /**
     * Renders a flagship labeled pill pin: [ (1) 故宫博物院 ] with downward pointer & soft shadow.
     */
    public static Drawable createLabeledUserPin(Context context, int orderNum, String name, boolean selected) {
        float d = context.getResources().getDisplayMetrics().density;
        String shortName = name == null ? "" : name.trim();
        int paren = shortName.indexOf('(');
        if (paren > 1) shortName = shortName.substring(0, paren);
        int cnParen = shortName.indexOf('（');
        if (cnParen > 1) shortName = shortName.substring(0, cnParen);
        if (shortName.length() > 6) shortName = shortName.substring(0, 6) + "…";

        Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        labelPaint.setColor(selected ? Color.parseColor("#1C1F26") : Color.parseColor("#6E7480"));
        labelPaint.setTextSize(11.5f * d);
        labelPaint.setTypeface(Typeface.DEFAULT_BOLD);

        float textW = shortName.isEmpty() ? 0 : labelPaint.measureText(shortName);
        float circleR = 10.5f * d;
        float pillH = 27f * d;
        float padL = 4f * d;
        float padR = shortName.isEmpty() ? 4f * d : 10f * d;
        float gap = shortName.isEmpty() ? 0 : 6f * d;
        float pillW = padL + circleR * 2 + gap + textW + padR;

        float margin = 4f * d;
        float tailH = 7f * d;
        int bmpW = (int) Math.ceil(pillW + margin * 2);
        int bmpH = (int) Math.ceil(pillH + tailH + margin * 2);

        Bitmap bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        float left = margin;
        float top = margin;
        float cx = bmpW / 2f;

        // Ground shadow dot
        Paint groundShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        groundShadow.setColor(Color.argb(55, 24, 26, 31));
        canvas.drawOval(cx - 5 * d, bmpH - 4 * d, cx + 5 * d, bmpH - 1 * d, groundShadow);

        // Pill shadow
        Paint cardShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        cardShadow.setColor(Color.argb(38, 28, 31, 38));
        RectF shadowRect = new RectF(left, top + 1.5f * d, left + pillW, top + pillH + 1.5f * d);
        canvas.drawRoundRect(shadowRect, pillH / 2f, pillH / 2f, cardShadow);

        // Downward pointer tail
        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setColor(selected ? Color.WHITE : Color.parseColor("#F5F4F0"));

        Path tail = new Path();
        tail.moveTo(cx - 5.5f * d, top + pillH - 1.5f * d);
        tail.lineTo(cx, top + pillH + tailH - 1f * d);
        tail.lineTo(cx + 5.5f * d, top + pillH - 1.5f * d);
        tail.close();
        canvas.drawPath(tail, bgPaint);

        // Main white pill
        RectF pillRect = new RectF(left, top, left + pillW, top + pillH);
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, bgPaint);

        // Hairline border
        Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(1.3f * d);
        strokePaint.setColor(selected ? Color.parseColor("#C85A32") : Color.parseColor("#D0CCC4"));
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, strokePaint);

        // Numbered circle inside left of pill
        float numCx = left + padL + circleR;
        float numCy = top + pillH / 2f;
        Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        circlePaint.setColor(selected ? Color.parseColor("#C85A32") : Color.parseColor("#9AA0AC"));
        canvas.drawCircle(numCx, numCy, circleR, circlePaint);

        Paint numText = new Paint(Paint.ANTI_ALIAS_FLAG);
        numText.setColor(Color.WHITE);
        numText.setTextSize(10.5f * d);
        numText.setTypeface(Typeface.DEFAULT_BOLD);
        numText.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics nfm = numText.getFontMetrics();
        String badgeChar = orderNum > 0 ? String.valueOf(orderNum) : "★";
        canvas.drawText(badgeChar, numCx, numCy - (nfm.ascent + nfm.descent) / 2f, numText);

        // Place name text
        if (!shortName.isEmpty()) {
            Paint.FontMetrics lfm = labelPaint.getFontMetrics();
            float textX = left + padL + circleR * 2 + gap;
            float textY = numCy - (lfm.ascent + lfm.descent) / 2f;
            canvas.drawText(shortName, textX, textY, labelPaint);
        }

        return new BitmapDrawable(context.getResources(), bmp);
    }
}
