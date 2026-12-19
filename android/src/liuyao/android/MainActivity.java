package liuyao.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDateTime;
import liuyao.core.LiuYaoBridge;

/** 六爻排盘 Android 版：内核复用桌面版，界面用原生控件重建。 */
public class MainActivity extends Activity {

    static final int PAPER = Color.rgb(251, 247, 238);
    static final int CARD = Color.rgb(255, 253, 248);
    static final int INK = Color.rgb(42, 37, 31);
    static final int MUTED = Color.rgb(128, 116, 99);
    static final int CINNABAR = Color.rgb(178, 58, 47);

    private LiuYaoBridge.ChartInfo info;
    private int yongPos = 0;
    private int[] onlineValues;
    private int onlineCount = 0;
    private int[] lastValues = new int[]{7, 7, 7, 7, 7, 7};
    private LocalDateTime time;
    private String question = "";

    private boolean showFu = true, showNotes = true, showKong = true, showTomb = true;

    private Button onlineButton;
    private EditText questionEdit;
    private LinearLayout rowsBox;
    private TextView chartHeader;
    private TextView chartFooter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        System.setProperty("liuyao.home", getFilesDir().getAbsolutePath());
        time = LocalDateTime.now().withSecond(0).withNano(0);
        refresh();
        setContentView(buildUi());
        render();
    }

    // ---------------------------------------------------------------- UI

    private View buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(PAPER);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(16), dp(14), dp(26));
        scroll.addView(root);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(top);

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        top.addView(titleBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        TextView title = new TextView(this);
        title.setText("六爻排盘");
        title.setTextColor(INK);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTypeface(null, Typeface.BOLD);
        titleBox.addView(title);

        TextView ver = new TextView(this);
        ver.setText("v0.0.27 · 手机版");
        ver.setTextColor(MUTED);
        ver.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        titleBox.addView(ver);

        Button settings = new Button(this);
        settings.setText("设置");
        settings.setAllCaps(false);
        settings.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        settings.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showSettings();
            }
        });
        top.addView(settings);

        LinearLayout actions = new LinearLayout(this);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.topMargin = dp(12);
        root.addView(actions, alp);

        Button cast = new Button(this);
        cast.setText("电脑排盘");
        cast.setAllCaps(false);
        cast.setTextColor(Color.WHITE);
        cast.setBackgroundColor(CINNABAR);
        cast.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                onCast();
            }
        });
        actions.addView(cast, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        onlineButton = new Button(this);
        onlineButton.setText("在线摇卦");
        onlineButton.setAllCaps(false);
        onlineButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        onlineButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                onTossOne();
            }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        olp.leftMargin = dp(8);
        actions.addView(onlineButton, olp);

        Button manual = new Button(this);
        manual.setText("手工指定");
        manual.setAllCaps(false);
        manual.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        manual.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showManual();
            }
        });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        mlp.leftMargin = dp(8);
        actions.addView(manual, mlp);

        questionEdit = new EditText(this);
        questionEdit.setHint("占问之事（可不填）");
        questionEdit.setSingleLine(true);
        questionEdit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        questionEdit.setTextColor(INK);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qlp.topMargin = dp(10);
        root.addView(questionEdit, qlp);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(CARD);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(12);
        root.addView(card, clp);

        chartHeader = new TextView(this);
        chartHeader.setTextColor(INK);
        chartHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        chartHeader.setTypeface(null, Typeface.BOLD);
        card.addView(chartHeader);

        rowsBox = new LinearLayout(this);
        rowsBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = dp(6);
        card.addView(rowsBox, blp);

        chartFooter = new TextView(this);
        chartFooter.setTextColor(MUTED);
        chartFooter.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        chartFooter.setPadding(0, dp(10), 0, 0);
        card.addView(chartFooter);

        LinearLayout shareRow = new LinearLayout(this);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(12);
        root.addView(shareRow, slp);

        Button copy = new Button(this);
        copy.setText("复制文字盘");
        copy.setAllCaps(false);
        copy.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        copy.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("六爻排盘", info == null ? "" : info.plain));
                Toast.makeText(MainActivity.this, "文字盘已复制", Toast.LENGTH_SHORT).show();
            }
        });
        shareRow.addView(copy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        Button share = new Button(this);
        share.setText("分享");
        share.setAllCaps(false);
        share.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        share.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Intent it = new Intent(Intent.ACTION_SEND);
                it.setType("text/plain");
                it.putExtra(Intent.EXTRA_TEXT, info == null ? "" : info.plain);
                startActivity(Intent.createChooser(it, "分享排盘"));
            }
        });
        LinearLayout.LayoutParams shlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        shlp.leftMargin = dp(8);
        shareRow.addView(share, shlp);

        return scroll;
    }

    // ---------------------------------------------------------------- 起卦

    private void refresh() {
        info = LiuYaoBridge.build(time, lastValues, question, yongPos, showFu, showNotes, showKong, showTomb);
    }

    private void onCast() {
        question = questionEdit == null ? "" : questionEdit.getText().toString().trim();
        onlineValues = null;
        onlineCount = 0;
        yongPos = 0;
        time = LocalDateTime.now().withSecond(0).withNano(0);
        lastValues = LiuYaoBridge.tossAll();
        refresh();
        LiuYaoBridge.record(time, lastValues);
        render();
        Toast.makeText(this, "六爻已成", Toast.LENGTH_SHORT).show();
    }

    private void onTossOne() {
        if (onlineValues == null || onlineCount >= 6) {
            onlineValues = new int[6];
            onlineCount = 0;
            yongPos = 0;
            time = LocalDateTime.now().withSecond(0).withNano(0);
        }
        onlineValues[onlineCount] = LiuYaoBridge.tossOne();
        onlineCount++;
        if (onlineCount >= 6) {
            question = questionEdit.getText().toString().trim();
            lastValues = onlineValues;
            onlineValues = null;
            onlineCount = 0;
            refresh();
            LiuYaoBridge.record(time, lastValues);
            Toast.makeText(this, "六爻已成", Toast.LENGTH_SHORT).show();
        }
        render();
    }

    private void showManual() {
        final Spinner[] spinners = new Spinner[6];
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(8), dp(18), dp(4));
        String[] labels = {"初爻", "二爻", "三爻", "四爻", "五爻", "上爻"};
        String[] values = {"6 老阴", "7 少阳", "8 少阴", "9 老阳"};
        for (int i = 0; i < 6; i++) {
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER_VERTICAL);
            TextView t = new TextView(this);
            t.setText(labels[i]);
            line.addView(t, new LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT));
            Spinner sp = new Spinner(this);
            ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, values);
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            sp.setAdapter(ad);
            sp.setSelection(1);
            spinners[i] = sp;
            line.addView(sp, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            box.addView(line);
        }
        new AlertDialog.Builder(this)
                .setTitle("手工指定六爻")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        int[] v = new int[6];
                        for (int i = 0; i < 6; i++) {
                            v[i] = 6 + spinners[i].getSelectedItemPosition();
                        }
                        question = questionEdit.getText().toString().trim();
                        yongPos = 0;
                        time = LocalDateTime.now().withSecond(0).withNano(0);
                        lastValues = v;
                        refresh();
                        LiuYaoBridge.record(time, lastValues);
                        render();
                    }
                })
                .show();
    }

    private void showSettings() {
        final CheckBox fu = check("显示伏神", showFu);
        final CheckBox kong = check("标注旬空", showKong);
        final CheckBox tomb = check("标注入墓", showTomb);
        final CheckBox notes = check("断卦注解", showNotes);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(8), dp(18), dp(4));
        box.addView(fu);
        box.addView(kong);
        box.addView(tomb);
        box.addView(notes);
        new AlertDialog.Builder(this)
                .setTitle("显示设置")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        showFu = fu.isChecked();
                        showKong = kong.isChecked();
                        showTomb = tomb.isChecked();
                        showNotes = notes.isChecked();
                        refresh();
                        render();
                    }
                })
                .show();
    }

    private CheckBox check(String label, boolean on) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
        c.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        c.setChecked(on);
        return c;
    }

    // ---------------------------------------------------------------- 渲染

    private void render() {
        if (info == null) {
            return;
        }
        onlineButton.setText(onlineValues == null ? "在线摇卦"
                : ("摇" + LiuYaoBridge.positionName(onlineCount + 1) + "爻 " + onlineCount + "/6"));
        chartHeader.setText(info.header);

        rowsBox.removeAllViews();
        for (int i = 5; i >= 0; i--) {
            rowsBox.addView(buildRow(i));
            View divider = new View(this);
            divider.setBackgroundColor(Color.argb(60, 223, 209, 187));
            rowsBox.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        }
        chartFooter.setText(info.footer);
    }

    private View buildRow(final int idx) {
        LiuYaoBridge.RowInfo row = info.rows[idx];
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(7), 0, dp(7));

        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        wrap.addView(line);

        TextView shen = new TextView(this);
        shen.setText(row.shen);
        shen.setTextColor(INK);
        shen.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        line.addView(shen, new LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView rel = new TextView(this);
        rel.setText(row.relation + (row.yong ? " ·用" : ""));
        rel.setTextColor(row.yong ? CINNABAR : INK);
        rel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        rel.setTypeface(null, Typeface.BOLD);
        line.addView(rel, new LinearLayout.LayoutParams(dp(76), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView na = new TextView(this);
        na.setText(row.naJia);
        na.setTextColor(MUTED);
        na.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        line.addView(na, new LinearLayout.LayoutParams(dp(62), ViewGroup.LayoutParams.WRAP_CONTENT));

        YaoView yao = new YaoView(this, row.yang, row.moving, false);
        line.addView(yao, new LinearLayout.LayoutParams(0, dp(22), 1));

        TextView shi = new TextView(this);
        shi.setText(row.shi);
        shi.setTextColor("世".equals(row.shi) ? CINNABAR : MUTED);
        shi.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        shi.setGravity(Gravity.CENTER);
        line.addView(shi, new LinearLayout.LayoutParams(dp(28), ViewGroup.LayoutParams.WRAP_CONTENT));

        if (row.sub != null && row.sub.length() > 0) {
            TextView note = new TextView(this);
            note.setText(row.sub);
            note.setTextColor(MUTED);
            note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
            note.setPadding(0, dp(3), 0, 0);
            wrap.addView(note);
        }

        wrap.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                showDetail(idx);
            }
        });
        return wrap;
    }

    private void showDetail(int idx) {
        final int pos = idx + 1;
        new AlertDialog.Builder(this)
                .setTitle("第" + LiuYaoBridge.positionName(pos) + "爻 详解")
                .setMessage(info.rows[idx].detail)
                .setNegativeButton("关闭", null)
                .setNeutralButton(yongPos == pos ? "取消用神" : "定为用神", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        yongPos = (yongPos == pos) ? 0 : pos;
                        refresh();
                        render();
                    }
                })
                .show();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ---------------------------------------------------------------- 爻象

    static class YaoView extends View {
        private final boolean yang;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        YaoView(Context c, boolean yang, boolean moving, boolean bian) {
            super(c);
            this.yang = yang;
            paint.setColor(moving ? CINNABAR : (bian ? Color.rgb(141, 90, 74) : Color.rgb(42, 37, 31)));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            float h = Math.min(getHeight() * 0.34f, 11f);
            float y = (getHeight() - h) / 2f;
            float seg = (w - 26f) / 2f;
            if (yang) {
                rect.set(6f, y, w - 6f, y + h);
                canvas.drawRoundRect(rect, h / 2f, h / 2f, paint);
            } else {
                rect.set(6f, y, 6f + seg, y + h);
                canvas.drawRoundRect(rect, h / 2f, h / 2f, paint);
                rect.set(w - 6f - seg, y, w - 6f, y + h);
                canvas.drawRoundRect(rect, h / 2f, h / 2f, paint);
            }
        }
    }
}
