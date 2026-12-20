package c.a;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SoundEffectConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class A extends Activity {

    static float D;
    static int dp(float v) { return Math.round(v * D); }

    static final MathContext MC10 = new MathContext(10, RoundingMode.HALF_UP);
    static final MathContext MC12 = new MathContext(12, RoundingMode.HALF_UP);
    static final MathContext MC15 = new MathContext(15, RoundingMode.HALF_UP);
    static MathContext mc(int p) { return p == 10 ? MC10 : (p == 15 ? MC15 : MC12); }

    static final class Theme {
        int bg, surf, key, keyAlt, text, dim, accent, accent2, op, fn, danger, mem, line, press;
        boolean dark;
        Theme(boolean d) {
            dark = d;
            if (d) {
                bg=0xFF0A0D13; surf=0xFF121722; key=0xFF1A2130; keyAlt=0xFF222B3D;
                text=0xFFE9EEF7; dim=0xFF7C879B; accent=0xFFFFB020; accent2=0xFFFF4D9D;
                op=0xFF3ED9C4; fn=0xFF7FA6FF; danger=0xFFFF5A6E;
                mem=0xFFC792EA; line=0xFF232C3D; press=0x40FFB020;
            } else {
                bg=0xFFF2EFE8; surf=0xFFFFFFFF; key=0xFFE9E4D9; keyAlt=0xFFDCD5C6;
                text=0xFF14181F; dim=0xFF5E6675; accent=0xFFB26A05; accent2=0xFFC2185B;
                op=0xFF0E7C6B; fn=0xFF2B4FA8; danger=0xFFC0392B;
                mem=0xFF6A3AB2; line=0xFFD6CFC0; press=0x40B26A05;
            }
        }
    }

    static final class CalcError extends Exception { CalcError(String m){ super(m); } }

    static final class Parser {
        final String s; int i; final boolean deg; final double ans, mem; boolean pct;
        Parser(String s, boolean deg, double ans, double mem) {
            this.s=s; this.deg=deg; this.ans=ans; this.mem=mem;
        }
        void ws(){ while(i<s.length() && Character.isWhitespace(s.charAt(i))) i++; }
        char peek(){ ws(); return i<s.length()? s.charAt(i) : 0; }
        boolean eat(char c){ ws(); if(i<s.length() && s.charAt(i)==c){ i++; return true; } return false; }
        CalcError dom(){ return new CalcError("Вне области определения"); }

        double parse() throws CalcError {
            double v = add(); ws();
            if (i < s.length()) throw new CalcError("Лишний символ «" + s.charAt(i) + "»");
            if (Double.isNaN(v)) throw dom();
            return v;
        }
        double add() throws CalcError {
            double l = mul();
            while (true) {
                char c = peek();
                if (c=='+') { i++; pct=false; double r=mul(); if(pct) r=l*r; l+=r; }
                else if (c=='-') { i++; pct=false; double r=mul(); if(pct) r=l*r; l-=r; }
                else break;
            }
            return l;
        }
        double mul() throws CalcError {
            double l = unary();
            while (true) {
                char c = peek();
                if (c=='*') { i++; pct=false; l *= unary(); }
                else if (c=='/') { i++; pct=false; double r=unary(); if(r==0) throw new CalcError("Деление на ноль"); l/=r; }
                else if (s.startsWith("mod", i)) { i+=3; pct=false; double r=unary(); if(r==0) throw new CalcError("Деление на ноль"); l%=r; }
                else if (c!=0 && (Character.isDigit(c)||c=='.'||c=='('||Character.isLetter(c))) { pct=false; l *= unary(); }
                else break;
            }
            return l;
        }
        double unary() throws CalcError {
            char c = peek();
            if (c=='-') { i++; return -unary(); }
            if (c=='+') { i++; return unary(); }
            return power();
        }
        double power() throws CalcError {
            double b = postfix();
            if (eat('^')) { double e = unary(); b = Math.pow(b, e); if (Double.isNaN(b)) throw dom(); }
            return b;
        }
        double postfix() throws CalcError {
            double v = atom();
            while (true) {
                char c = peek();
                if (c=='!') { i++; v = fact(v); }
                else if (c=='%') { i++; v /= 100.0; pct = true; }
                else break;
            }
            return v;
        }
        double atom() throws CalcError {
            char c = peek();
            if (c==0) throw new CalcError("Не хватает операнда");
            if (c=='(') { i++; double v=add(); if(!eat(')')) throw new CalcError("Незакрытая скобка"); return v; }
            if (Character.isDigit(c) || c=='.') return number();
            if (Character.isLetter(c)) {
                int st=i;
                while (i<s.length() && (Character.isLetterOrDigit(s.charAt(i))||s.charAt(i)=='_')) i++;
                String n = s.substring(st,i).toLowerCase(Locale.ROOT);
                if (n.equals("pi")) return Math.PI;
                if (n.equals("tau")) return Math.PI*2;
                if (n.equals("e")) return Math.E;
                if (n.equals("ans")) return ans;
                if (n.equals("m")) return mem;
                if (!eat('(')) throw new CalcError("После «" + n + "» нужна скобка");
                double a = add();
                if (!eat(')')) throw new CalcError("Незакрытая скобка");
                return fn(n, a);
            }
            throw new CalcError("Неожиданный символ «" + c + "»");
        }
        double number() throws CalcError {
            int st=i;
            while (i<s.length() && (Character.isDigit(s.charAt(i))||s.charAt(i)=='.')) i++;
            if (i<s.length() && (s.charAt(i)=='e'||s.charAt(i)=='E')) {
                int j=i+1;
                if (j<s.length() && (s.charAt(j)=='+'||s.charAt(j)=='-')) j++;
                if (j<s.length() && Character.isDigit(s.charAt(j))) { i=j; while(i<s.length()&&Character.isDigit(s.charAt(i))) i++; }
            }
            try { return Double.parseDouble(s.substring(st,i)); }
            catch (Exception ex) { throw new CalcError("Неверное число"); }
        }
        static double fact(double v) throws CalcError {
            if (v<0 || v!=Math.rint(v) || v>170) throw new CalcError("Факториал: целое 0…170");
            double r=1; for (int k=2;k<=(int)v;k++) r*=k; return r;
        }
        double fn(String n, double a) throws CalcError {
            double k = deg ? Math.PI/180.0 : 1.0;
            if (n.equals("sin")) { double v=Math.sin(a*k); return Math.abs(v)<1e-12?0:v; }
            if (n.equals("cos")) { double v=Math.cos(a*k); return Math.abs(v)<1e-12?0:v; }
            if (n.equals("tan")) { double v=Math.tan(a*k); if(Math.abs(v)>1e15) throw dom(); return Math.abs(v)<1e-12?0:v; }
            if (n.equals("asin")) { if(a<-1||a>1) throw dom(); return Math.asin(a)/k; }
            if (n.equals("acos")) { if(a<-1||a>1) throw dom(); return Math.acos(a)/k; }
            if (n.equals("atan")) return Math.atan(a)/k;
            if (n.equals("ln")) { if(a<=0) throw dom(); return Math.log(a); }
            if (n.equals("log")) { if(a<=0) throw dom(); return Math.log10(a); }
            if (n.equals("log2")) { if(a<=0) throw dom(); return Math.log(a)/Math.log(2); }
            if (n.equals("exp")) return Math.exp(a);
            if (n.equals("sqrt")) { if(a<0) throw dom(); return Math.sqrt(a); }
            if (n.equals("cbrt")) return Math.cbrt(a);
            if (n.equals("abs")) return Math.abs(a);
            if (n.equals("floor")) return Math.floor(a);
            if (n.equals("ceil")) return Math.ceil(a);
            if (n.equals("round")) return Math.rint(a);
            throw new CalcError("Неизвестная функция «" + n + "»");
        }
    }

    static String fmt(double v, int prec, boolean group) {
        if (Double.isNaN(v)) return "не определено";
        if (Double.isInfinite(v)) return v>0 ? "∞" : "−∞";
        if (v==0) return "0";
        if (v == Math.rint(v) && Math.abs(v) < 1e15) {
            String s = Long.toString((long) v);
            return group ? group(s) : s;
        }
        BigDecimal b = new BigDecimal(v).round(mc(prec)).stripTrailingZeros();
        int exp = b.precision() - b.scale() - 1;
        String out = (exp>=-7 && exp<16) ? b.toPlainString() : b.movePointLeft(exp).toPlainString()+"e"+exp;
        return group ? group(out) : out;
    }
    static String group(String s) {
        int e = s.indexOf('e'); if (e<0) e = s.length();
        int dot = s.indexOf('.'); if (dot<0 || dot>e) dot = e;
        int start = (s.startsWith("-")||s.startsWith("−")) ? 1 : 0;
        if (dot-start <= 4) return s;
        StringBuilder r = new StringBuilder(s.substring(0,start));
        int n = dot-start;
        for (int k=start;k<dot;k++) { r.append(s.charAt(k)); int left=n-(k-start)-1; if (left>0 && left%3==0) r.append('\u2009'); }
        r.append(s.substring(dot));
        return r.toString();
    }

    static String spoken(String a, String label) {
        if (a.equals("eq")) return "равно";
        if (a.equals("del")) return "удалить символ";
        if (a.equals("ac")) return "сбросить всё";
        if (a.equals("neg")) return "сменить знак";
        if (a.equals("page")) return "сменить панель";
        if (a.equals("second")) return "вторая функция";
        if (a.equals("mplus")) return "прибавить в память";
        if (a.equals("mr")) return "вставить из памяти";
        if (a.equals("mc")) return "очистить память";
        if (a.equals("ans")) return "последний ответ";
        if (a.equals("inv")) return "обратное значение";
        if (a.equals("sq")) return "в квадрат";
        if (a.equals("cube")) return "в куб";
        if (a.equals("eexp")) return "умножить на десять в степени";
        if (a.equals("pow10(")) return "десять в степени";
        if (a.equals("*")) return "умножить";
        if (a.equals("/")) return "разделить";
        if (a.equals("-")) return "минус";
        if (a.equals("+")) return "плюс";
        if (a.equals("^")) return "в степени";
        if (a.equals("%")) return "процент";
        if (a.equals("!")) return "факториал";
        if (a.equals(" mod ")) return "остаток от деления";
        if (a.equals("(")) return "открыть скобку";
        if (a.equals(")")) return "закрыть скобку";
        if (a.equals(".")) return "запятая";
        if (a.equals("π")) return "пи";
        if (a.equals("τ")) return "тау";
        if (a.equals("sqrt(")) return "квадратный корень";
        if (a.equals("cbrt(")) return "кубический корень";
        if (a.equals("abs(")) return "модуль";
        if (a.equals("floor(")) return "округление вниз";
        if (a.equals("ceil(")) return "округление вверх";
        if (a.equals("round(")) return "округление";
        if (a.equals("exp(")) return "экспонента";
        return label;
    }

    static final class Calc {
        StringBuilder ex = new StringBuilder();
        int cur = 0;
        double ans = 0, mem = 0;
        boolean deg = true, evaluated = false, group = true;
        int prec = 12;
        String err = null, result = null, prev = null, prevSrc = null;

        String plain(double v) { return fmt(v, prec, false).replace('−','-'); }
        void startNew() { ex.setLength(0); cur=0; evaluated=false; result=null; }

        void ins(String s) {
            if (evaluated) startNew();
            if (s.equals(".")) {
                int a = cur; while (a>0 && (Character.isDigit(ex.charAt(a-1)) || ex.charAt(a-1)=='.')) a--;
                int b = cur; while (b<ex.length() && (Character.isDigit(ex.charAt(b)) || ex.charAt(b)=='.')) b++;
                String seg = ex.substring(a,b);
                if (seg.indexOf('.') >= 0) return;
                if (seg.isEmpty()) s = "0.";
            }
            ex.insert(cur, s); cur += s.length(); err=null;
        }
        void insOp(String s) {
            if (evaluated) { String p=plain(ans); ex.setLength(0); ex.append(p); cur=p.length(); evaluated=false; result=null; }
            ex.insert(cur, s); cur += s.length(); err=null;
        }
        void del() {
            if (evaluated) { String p=plain(ans); ex.setLength(0); ex.append(p); cur=p.length(); evaluated=false; result=null; }
            if (cur>0) { ex.deleteCharAt(cur-1); cur--; }
            err=null;
        }
        void negate() {
            String s = ex.toString();
            if (evaluated) { startNew(); s=""; }
            if (s.startsWith("-(") && s.endsWith(")")) { ex.setLength(0); ex.append(s.substring(2, s.length()-1)); cur=ex.length(); }
            else if (s.isEmpty()) { ex.append("-"); cur=1; }
            else { ex.setLength(0); ex.append("-(").append(s).append(")"); cur=ex.length(); }
            err=null;
        }
        void inv() {
            String s = evaluated ? plain(ans) : ex.toString();
            ex.setLength(0);
            if (s.isEmpty()) { ex.append("1/("); cur=ex.length(); }
            else { ex.append("1/(").append(s).append(")"); cur=ex.length(); }
            evaluated=false; result=null; err=null;
        }
        String norm() {
            String s = ex.toString()
                .replace('×','*').replace('÷','/').replace('−','-').replace('–','-')
                .replace("π","pi").replace("τ","tau").replace("√","sqrt").replace("∛","cbrt")
                .replace(',','.').replace('\u2009',' ');
            int open=0;
            for (int k=0;k<s.length();k++) { char c=s.charAt(k); if(c=='(') open++; else if(c==')'&&open>0) open--; }
            StringBuilder b=new StringBuilder(s);
            while (open-- > 0) b.append(')');
            return b.toString();
        }
        Double value() {
            String s = norm();
            if (s.trim().isEmpty()) return null;
            try { return new Parser(s, deg, ans, mem).parse(); }
            catch (CalcError e) { err = e.getMessage(); return null; }
            catch (Exception e) { err = "Ошибка выражения"; return null; }
        }
        void preview() {
            if (evaluated || ex.length()==0) { prev=null; prevSrc=null; return; }
            String s = ex.toString();
            if (s.equals(prevSrc)) return;
            prevSrc = s;
            prev = null;
            String save = err;
            Double v = value();
            err = save;
            if (v != null) { String f = fmt(v, prec, group); if (!f.equals(s)) prev = f; }
        }
    }

    static final class Rec {
        final String e, r; final long t; String time, low;
        Rec(String e,String r,long t){ this.e=e; this.r=r; this.t=t; }
    }

    SharedPreferences sp;
    Theme th;
    Calc calc = new Calc();
    ArrayList<Rec> hist = new ArrayList<Rec>();
    ArrayList<Rec> undoHist = null;
    String undoExpr = null, histCache = null;
    boolean sci = false, second = false, sound = true, histOpen = false, undoShown = false, histBuilt = false;
    int lastCount = -1;
    Typeface tfReg, tfBold, tfMono;
    AccessibilityManager am;

    Bar bar; Options opt; Display disp; Keys keys;
    LinearLayout root, histPanel; FrameLayout stack;
    ListView list; HistAdapter adapter; EditText search; TextView emptyView, undoBtn, countLbl;

    final Runnable flush = new Runnable(){ public void run(){ save(); } };

    @Override public void onCreate(Bundle b) {
        sp = getSharedPreferences("calc", MODE_PRIVATE);
        boolean dark = sp.getBoolean("dark", true);
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(b);
        D = getResources().getDisplayMetrics().density;
        th = new Theme(dark);
        tfReg = Typeface.create("sans-serif", Typeface.NORMAL);
        tfBold = Typeface.create("sans-serif", Typeface.BOLD);
        tfMono = Typeface.MONOSPACE;
        am = (AccessibilityManager) getSystemService(Context.ACCESSIBILITY_SERVICE);
        load();

        getWindow().setStatusBarColor(th.bg);
        getWindow().setNavigationBarColor(th.bg);
        getWindow().setFormat(android.graphics.PixelFormat.RGB_565);
        if (!dark && Build.VERSION.SDK_INT >= 23)
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(th.bg);

        bar = new Bar(this);
        opt = new Options(this);
        disp = new Display(this);
        keys = new Keys(this);

        stack = new FrameLayout(this);
        stack.addView(keys, new FrameLayout.LayoutParams(-1,-1));

        root.addView(bar, new LinearLayout.LayoutParams(-1, dp(42)));
        root.addView(opt, new LinearLayout.LayoutParams(-1, dp(40)));
        root.addView(disp, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(stack, new LinearLayout.LayoutParams(-1, 0, 2.4f));
        setContentView(root);
        applyOrientation(getResources().getConfiguration());
        refresh();
    }

    void applyOrientation(Configuration c) {
        boolean land = c.orientation == Configuration.ORIENTATION_LANDSCAPE;
        LinearLayout.LayoutParams pd = (LinearLayout.LayoutParams) disp.getLayoutParams();
        LinearLayout.LayoutParams pk = (LinearLayout.LayoutParams) stack.getLayoutParams();
        pd.weight = land ? 0.5f : 1f;
        pk.weight = land ? 2.5f : 2.4f;
        bar.getLayoutParams().height = dp(land ? 34 : 42);
        opt.getLayoutParams().height = dp(land ? 34 : 40);
        root.requestLayout();
    }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); applyOrientation(c); }
    @Override protected void onPause() { super.onPause(); save(); }
    @Override protected void onDestroy() { root.removeCallbacks(flush); super.onDestroy(); }

    void histChanged() { histCache = null; }
    void saveSoon() { root.removeCallbacks(flush); root.postDelayed(flush, 900); }
    void save() {
        root.removeCallbacks(flush);
        if (histCache == null) {
            StringBuilder sb = new StringBuilder();
            for (int k=0;k<hist.size();k++) { Rec r=hist.get(k); sb.append(r.e).append('\u0001').append(r.r).append('\u0001').append(r.t).append('\n'); }
            histCache = sb.toString();
        }
        sp.edit().putString("ex", calc.ex.toString()).putInt("cur", calc.cur)
          .putString("ans", String.valueOf(calc.ans)).putString("mem", String.valueOf(calc.mem))
          .putBoolean("deg", calc.deg).putBoolean("group", calc.group).putInt("prec", calc.prec)
          .putBoolean("dark", th.dark).putBoolean("sound", sound).putBoolean("sci", sci)
          .putString("hist", histCache).apply();
    }
    void load() {
        calc.ex = new StringBuilder(sp.getString("ex",""));
        calc.cur = Math.min(sp.getInt("cur",0), calc.ex.length());
        calc.ans = dbl(sp.getString("ans","0"));
        calc.mem = dbl(sp.getString("mem","0"));
        calc.deg = sp.getBoolean("deg", true);
        calc.group = sp.getBoolean("group", true);
        calc.prec = sp.getInt("prec", 12);
        sound = sp.getBoolean("sound", true);
        sci = sp.getBoolean("sci", false);
        String h = sp.getString("hist","");
        int p = 0;
        while (p < h.length()) {
            int n = h.indexOf('\n', p); if (n<0) break;
            String line = h.substring(p,n); p = n+1;
            int a = line.indexOf('\u0001'), b2 = line.indexOf('\u0001', a+1);
            if (a<0||b2<0) continue;
            hist.add(new Rec(line.substring(0,a), line.substring(a+1,b2), lng(line.substring(b2+1))));
        }
        histChanged();
    }
    static double dbl(String s){ try { return Double.parseDouble(s); } catch(Exception e){ return 0; } }
    static long lng(String s){ try { return Long.parseLong(s); } catch(Exception e){ return 0; } }

    void feedback() {
        if (!sound) return;
        keys.playSoundEffect(SoundEffectConstants.CLICK);
        keys.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    void act(String a) {
        feedback();
        boolean commit = false;
        int scope = 0;                       // 0 — дисплей, 1 — плюс строка состояния, 2 — всё
        if (a.equals("del")) calc.del();
        else if (a.equals("ac")) { undoExpr = calc.ex.toString(); undoHist = null; calc.startNew(); calc.err=null; }
        else if (a.equals("eq")) { equals(); return; }
        else if (a.equals("page")) { sci = !sci; second = false; commit = true; scope = 2; }
        else if (a.equals("second")) { second = !second; scope = 2; }
        else if (a.equals("neg")) calc.negate();
        else if (a.equals("sq")) calc.insOp("^2");
        else if (a.equals("cube")) calc.insOp("^3");
        else if (a.equals("inv")) calc.inv();
        else if (a.equals("eexp")) calc.insOp("*10^(");
        else if (a.equals("pow10(")) calc.insOp("10^(");
        else if (a.equals("mplus")) {
            Double v = calc.evaluated ? Double.valueOf(calc.ans) : calc.value();
            if (v == null) toast("Нечего добавлять в память");
            else { calc.mem += v.doubleValue(); toast("M = " + fmt(calc.mem, calc.prec, calc.group)); commit = true; scope = 1; }
        }
        else if (a.equals("mr")) calc.ins(calc.plain(calc.mem));
        else if (a.equals("mc")) { calc.mem = 0; toast("Память очищена"); commit = true; scope = 1; }
        else if (a.equals("+")||a.equals("-")||a.equals("*")||a.equals("/")||a.equals("^")
              ||a.equals("%")||a.equals("!")||a.equals(" mod ")) calc.insOp(a);
        else calc.ins(a);
        if (scope == 2) refresh(); else if (scope == 1) refreshChrome(); else refreshDisplay();
        if (commit) saveSoon();
    }

    void equals() {
        String src = calc.ex.toString();
        if (src.trim().isEmpty()) { refreshDisplay(); return; }
        calc.err = null;
        Double v = calc.value();
        if (v == null) { if (calc.err==null) calc.err="Ошибка выражения"; refreshDisplay(); return; }
        calc.ans = v.doubleValue();
        calc.result = fmt(calc.ans, calc.prec, calc.group);
        calc.evaluated = true;
        if (!src.equals(calc.result)) {
            hist.add(0, new Rec(src, calc.result, System.currentTimeMillis()));
            while (hist.size() > 300) hist.remove(hist.size()-1);
            histChanged();
            if (histBuilt) adapter.rebuild(search.getText().toString());
        }
        if (am != null && am.isEnabled()) disp.announceForAccessibility(calc.result);
        refreshResult();
        saveSoon();
    }

    void refreshDisplay() {
        calc.preview();
        syncUndo();
        disp.invalidate();
    }
    void refreshResult() {
        calc.prevSrc = null;
        calc.preview();
        syncUndo();
        syncCount();
        disp.invalidate();
    }
    void refreshChrome() {
        calc.prevSrc = null;
        calc.preview();
        syncUndo();
        syncCount();
        bar.invalidate();
        disp.invalidate();
    }
    void refresh() {
        calc.prevSrc = null;
        calc.preview();
        syncUndo();
        syncCount();
        bar.invalidate(); opt.invalidate(); disp.invalidate(); keys.invalidate();
    }
    void syncUndo() {
        boolean u = (undoExpr != null || undoHist != null);
        if (u != undoShown) {
            undoShown = u;
            if (undoBtn != null) undoBtn.setVisibility(u ? View.VISIBLE : View.GONE);
            bar.invalidate();
        }
    }
    void syncCount() {
        if (hist.size() != lastCount) {
            lastCount = hist.size();
            if (countLbl != null) countLbl.setText(lastCount + " записей");
            opt.invalidateChip(6);
        }
    }

    void undo() {
        if (undoHist != null) { hist.clear(); hist.addAll(undoHist); undoHist = null; histChanged(); if (histBuilt) adapter.rebuild(search.getText().toString()); }
        if (undoExpr != null) { calc.ex = new StringBuilder(undoExpr); calc.cur = calc.ex.length(); calc.evaluated=false; calc.result=null; undoExpr = null; }
        refresh(); saveSoon();
    }

    void copy(String s, String label) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("calc", s));
        toast(label + " скопирован");
    }
    void paste() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount()>0) {
            CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (t != null) { calc.ins(t.toString().trim()); refreshDisplay(); }
        }
    }

    void toggleHistory() {
        if (!histOpen && !histBuilt) ensureHistory();
        histOpen = !histOpen;
        histPanel.setVisibility(histOpen ? View.VISIBLE : View.GONE);
        keys.setVisibility(histOpen ? View.GONE : View.VISIBLE);
        if (histOpen) adapter.rebuild(search.getText().toString());
        refresh();
    }

    void toggleTheme() {
        th = new Theme(!th.dark);
        save();
        recreate();
    }

    final class Bar extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF undoR = new RectF();
        Bar(Context c){ super(c); setContentDescription("Строка состояния и отмена"); }
        @Override protected void onDraw(Canvas c) {
            int w=getWidth(), h=getHeight();
            c.drawColor(th.bg);
            p.setTypeface(tfBold);
            p.setTextSize(dp(15)); p.setTextAlign(Paint.Align.LEFT);
            p.setColor(th.accent); c.drawText("CALC", dp(14), h*0.62f, p);
            p.setColor(th.line); c.drawRect(dp(58), h*0.28f, dp(59), h*0.72f, p);
            p.setTypeface(tfMono); p.setTextSize(dp(11)); p.setColor(th.dim);
            StringBuilder st = new StringBuilder(calc.deg ? "DEG" : "RAD");
            if (calc.mem != 0) st.append("  M=").append(fmt(calc.mem, 6, false));
            if (second) st.append("  2nd");
            c.drawText(st.toString(), dp(68), h*0.62f, p);
            if (undoShown) {
                String t = "ОТМЕНИТЬ";
                p.setTypeface(tfBold); p.setTextSize(dp(11));
                float tw = p.measureText(t);
                undoR.set(w-tw-dp(30), h*0.18f, w-dp(10), h*0.82f);
                p.setColor(th.accent2); c.drawRoundRect(undoR, dp(10), dp(10), p);
                p.setColor(0xFF0A0D13); p.setTextAlign(Paint.Align.CENTER);
                c.drawText(t, undoR.centerX(), undoR.centerY()+dp(4), p);
                p.setTextAlign(Paint.Align.LEFT);
            }
            p.setColor(th.line); c.drawRect(0, h-1, w, h, p);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked()==MotionEvent.ACTION_DOWN && undoShown && undoR.contains(e.getX(), e.getY())) {
                feedback(); undo(); return true;
            }
            return true;
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("c.a.Bar");
            info.setText((calc.deg ? "DEG" : "RAD") + (calc.mem!=0 ? " M=" + fmt(calc.mem,6,false) : "") + (undoShown ? " ОТМЕНИТЬ" : ""));
        }
    }

    final class Options extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF r = new RectF();
        String[] labCache; boolean[] actCache; int labSig;
        final int[] loc = new int[2];
        AccessibilityNodeProvider acc;
        Options(Context c){ super(c); setContentDescription("Настройки калькулятора"); }
        int sig() {
            return (calc.deg?1:0) | (th.dark?2:0) | (sound?4:0) | (calc.group?8:0)
                 | (calc.prec<<4) | (sci?1024:0) | (histOpen?2048:0) | (hist.size()<<12);
        }
        String[] labels() {
            int s = sig();
            if (labCache == null || s != labSig) {
                labSig = s;
                labCache = new String[]{
                    calc.deg ? "DEG" : "RAD",
                    th.dark ? "☾" : "☀",
                    sound ? "ЗВУК" : "ТИХО",
                    calc.group ? "1 234" : "1234",
                    calc.prec + " зн",
                    sci ? "123" : "ƒx",
                    "☰ " + hist.size()
                };
                actCache = new boolean[]{ true, th.dark, sound, calc.group, true, sci, histOpen };
            }
            return labCache;
        }
        String desc(int i) {
            switch (i) {
                case 0: return "единицы углов";
                case 1: return "тема оформления";
                case 2: return "звук и вибрация";
                case 3: return "разделение разрядов";
                case 4: return "значащих цифр";
                case 5: return "панель функций";
                default: return "история вычислений";
            }
        }
        void chipRect(int i) {
            int w=getWidth(), h=getHeight();
            float gap = dp(4), cw = (w - gap*8) / 7f;
            float l = gap + i*(cw+gap);
            r.set(l, dp(4), l+cw, h-dp(6));
        }
        void invalidateChip(int i) {
            chipRect(i);
            invalidate((int)Math.floor(r.left)-1, (int)Math.floor(r.top)-1,
                       (int)Math.ceil(r.right)+1, (int)Math.ceil(r.bottom)+1);
        }
        void chip(int i) {
            if (i<0||i>6) return;
            if (i==1) { toggleTheme(); return; }
            feedback();
            if (i==0) calc.deg = !calc.deg;
            else if (i==2) sound = !sound;
            else if (i==3) calc.group = !calc.group;
            else if (i==4) calc.prec = calc.prec==10 ? 12 : (calc.prec==12 ? 15 : 10);
            else if (i==5) sci = !sci;
            else if (i==6) { toggleHistory(); return; }
            if (calc.evaluated && calc.result!=null) calc.result = fmt(calc.ans, calc.prec, calc.group);
            refresh(); saveSoon();
        }
        @Override protected void onDraw(Canvas c) {
            int w=getWidth(), h=getHeight();
            String[] L = labels(); boolean[] A = actCache;
            float gap = dp(4), cw = (w - gap*8) / 7f;
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(tfBold);
            for (int i=0;i<7;i++) {
                chipRect(i);
                if (c.quickReject(r)) continue;
                p.setColor(th.bg);
                c.drawRect(r.left-gap*0.5f, 0, r.right+gap*0.5f, h, p);
                p.setColor(A[i] ? th.keyAlt : th.key);
                c.drawRoundRect(r, dp(9), dp(9), p);
                if (A[i]) { p.setColor(th.accent); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1));
                    c.drawRoundRect(r, dp(9), dp(9), p); p.setStyle(Paint.Style.FILL); }
                float ts = dp(11);
                p.setTextSize(ts);
                while (p.measureText(L[i]) > cw-dp(8) && ts > dp(7)) { ts -= dp(0.5f); p.setTextSize(ts); }
                p.setColor(A[i] ? th.accent : th.dim);
                c.drawText(L[i], r.centerX(), r.centerY()+ts*0.36f, p);
            }
            p.setColor(th.line); c.drawRect(0, h-1, w, h, p);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked()!=MotionEvent.ACTION_DOWN) return true;
            int w=getWidth(); float gap=dp(4), cw=(w-gap*8)/7f;
            chip((int)((e.getX()-gap)/(cw+gap)));
            return true;
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("c.a.Options");
            StringBuilder b = new StringBuilder();
            String[] L = labels();
            for (int i=0;i<L.length;i++) { if (i>0) b.append(' '); b.append(L[i]); }
            info.setText(b.toString());
        }
        @Override public AccessibilityNodeProvider getAccessibilityNodeProvider() {
            if (acc == null) acc = new AccessibilityNodeProvider() {
                @Override public AccessibilityNodeInfo createAccessibilityNodeInfo(int id) {
                    if (id == HOST_VIEW_ID) {
                        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(Options.this);
                        Options.this.onInitializeAccessibilityNodeInfo(info);
                        for (int i=0;i<7;i++) info.addChild(Options.this, i);
                        return info;
                    }
                    if (id<0||id>6) return null;
                    chipRect(id);
                    getLocationOnScreen(loc);
                    AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(Options.this, id);
                    info.setPackageName(getContext().getPackageName());
                    info.setClassName("android.widget.Button");
                    info.setText(labels()[id]);
                    info.setContentDescription(desc(id));
                    info.setClickable(true); info.setEnabled(true); info.setVisibleToUser(true);
                    info.setBoundsInParent(new Rect((int)r.left,(int)r.top,(int)r.right,(int)r.bottom));
                    info.setBoundsInScreen(new Rect((int)r.left+loc[0],(int)r.top+loc[1],(int)r.right+loc[0],(int)r.bottom+loc[1]));
                    info.setParent(Options.this);
                    info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
                    return info;
                }
                @Override public boolean performAction(int id, int action, Bundle args) {
                    if (action == AccessibilityNodeInfo.ACTION_CLICK) { chip(id); return true; }
                    return false;
                }
                @Override public List<AccessibilityNodeInfo> findAccessibilityNodeInfosByText(String text, int id) {
                    ArrayList<AccessibilityNodeInfo> out = new ArrayList<AccessibilityNodeInfo>();
                    if (text == null) return out;
                    String q = text.toLowerCase(Locale.ROOT);
                    String[] L = labels();
                    for (int i=0;i<7;i++) if (L[i].toLowerCase(Locale.ROOT).contains(q)) {
                        AccessibilityNodeInfo ni = createAccessibilityNodeInfo(i);
                        if (ni != null) out.add(ni);
                    }
                    return out;
                }
            };
            return acc;
        }
    }

    final class Display extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF box = new RectF();
        float off = 0; int downX, downY; long downT; boolean moved;
        final Runnable longPress = new Runnable(){ public void run(){ menu(); } };
        Display(Context c){ super(c); setContentDescription("Дисплей калькулятора"); }

        @Override protected void onDraw(Canvas c) {
            int w=getWidth(), h=getHeight();
            box.set(dp(10), dp(6), w-dp(10), h-dp(6));
            p.setColor(th.surf);
            c.drawRoundRect(box, dp(16), dp(16), p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1)); p.setColor(th.line);
            c.drawRoundRect(box, dp(16), dp(16), p); p.setStyle(Paint.Style.FILL);
            p.setColor(th.accent);
            c.drawRect(box.left+dp(1), box.top+dp(14), box.left+dp(4), box.bottom-dp(14), p);

            float padL = box.left + dp(16), padR = box.right - dp(14);
            float avail = padR - padL;
            p.setTypeface(tfMono); p.setTextAlign(Paint.Align.LEFT);

            String main = calc.evaluated ? calc.result : calc.ex.toString();
            if (main == null) main = "";
            int caret = Math.min(calc.cur, main.length());
            float ts = dp(calc.evaluated ? 34 : 28);
            p.setTextSize(ts);
            while (p.measureText(main) > avail && ts > dp(15)) { ts -= dp(1); p.setTextSize(ts); }
            float tw = p.measureText(main);

            c.save(); c.clipRect(box);
            float baseY = box.top + (box.height()*0.52f);
            float x;
            if (tw <= avail) { off = 0; x = padR - tw; }
            else {
                float caretX = p.measureText(main, 0, caret);
                off = Math.max(0, Math.min(caretX - avail*0.55f, tw - avail));
                x = padL - off;
            }
            p.setColor(calc.evaluated ? th.accent : th.text);
            c.drawText(main, x, baseY, p);
            if (!calc.evaluated) {
                float caretX = x + p.measureText(main, 0, caret);
                p.setColor(th.accent);
                c.drawRect(caretX, baseY-ts*0.78f, caretX+dp(2), baseY+ts*0.16f, p);
            }
            c.restore();

            p.setTextAlign(Paint.Align.RIGHT);
            float y2 = box.bottom - dp(16);
            if (calc.err != null) {
                p.setTypeface(tfReg); p.setTextSize(dp(13));
                p.setColor(th.danger); c.drawText(calc.err, padR, y2, p);
            } else if (calc.evaluated) {
                p.setTypeface(tfMono);
                String s = calc.ex.toString();
                p.setTextSize(dp(13));
                while (p.measureText(s) > avail && p.getTextSize() > dp(8)) p.setTextSize(p.getTextSize()-dp(0.5f));
                p.setColor(th.dim);
                c.drawText(s, padR, box.top + dp(22), p);
                p.setTypeface(tfReg); p.setTextSize(dp(11));
                c.drawText("долгое нажатие — меню", padR, y2, p);
            } else if (calc.prev != null) {
                p.setTypeface(tfMono); p.setTextSize(dp(20));
                String s = "= " + calc.prev;
                while (p.measureText(s) > avail && p.getTextSize() > dp(11)) p.setTextSize(p.getTextSize()-dp(1));
                p.setColor(th.op); c.drawText(s, padR, y2, p);
            } else {
                p.setTypeface(tfReg); p.setTextSize(dp(12));
                p.setColor(th.dim); c.drawText("введите выражение", padR, y2, p);
            }
        }
        void menu() {
            if (!isAttachedToWindow()) return;
            PopupMenu m = new PopupMenu(A.this, this);
            m.getMenu().add("Копировать результат");
            m.getMenu().add("Копировать выражение");
            m.getMenu().add("Вставить");
            m.getMenu().add("Очистить (AC)");
            m.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener(){
                public boolean onMenuItemClick(android.view.MenuItem it) {
                    String t = String.valueOf(it.getTitle());
                    if (t.startsWith("Копировать результат")) {
                        Double v = calc.evaluated ? Double.valueOf(calc.ans) : calc.value();
                        if (v!=null) copy(calc.plain(v.doubleValue()), "Результат"); else toast("Нет результата");
                    } else if (t.startsWith("Копировать выражение")) copy(calc.ex.toString(), "Выражение");
                    else if (t.startsWith("Вставить")) paste();
                    else act("ac");
                    return true;
                }
            });
            m.show();
        }
        @Override protected void onDetachedFromWindow() { removeCallbacks(longPress); super.onDetachedFromWindow(); }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("c.a.Display");
            String t = (calc.evaluated && calc.result != null) ? calc.result : calc.ex.toString();
            if (calc.err != null) t = t + " | " + calc.err;
            info.setText(t);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            float x=e.getX(), y=e.getY();
            if (e.getActionMasked()==MotionEvent.ACTION_DOWN) {
                downX=(int)x; downY=(int)y; downT=System.currentTimeMillis(); moved=false;
                postDelayed(longPress, 480);
            } else if (e.getActionMasked()==MotionEvent.ACTION_MOVE) {
                if (Math.abs(x-downX)>dp(8) || Math.abs(y-downY)>dp(8)) { moved=true; removeCallbacks(longPress); }
                if (moved) { off = Math.max(0, off - (x-downX)); downX=(int)x; invalidate(); }
            } else if (e.getActionMasked()==MotionEvent.ACTION_UP) {
                removeCallbacks(longPress);
                if (!moved && System.currentTimeMillis()-downT < 480) placeCaret(x);
            } else removeCallbacks(longPress);
            return true;
        }
        void placeCaret(float x) {
            if (calc.evaluated) return;
            String s = calc.ex.toString();
            p.setTypeface(tfMono);
            float ts = dp(28); p.setTextSize(ts);
            float avail = box.width()-dp(30);
            while (p.measureText(s) > avail && ts > dp(15)) { ts -= dp(1); p.setTextSize(ts); }
            float tw = p.measureText(s);
            float start = tw<=avail ? box.right-dp(14)-tw : box.left+dp(16)-off;
            int best = s.length();
            for (int k=0;k<=s.length();k++) {
                float cx = start + p.measureText(s, 0, k);
                if (cx >= x - dp(6)) { best = k; break; }
            }
            calc.cur = best; feedback(); invalidate();
        }
    }

    static final class K {
        String l, a, al, aa; int t;
        K(String l,String a,int t){ this.l=l; this.a=a; this.t=t; }
        K alt(String l,String a){ this.al=l; this.aa=a; return this; }
    }
    final K[] basic = new K[]{
        new K("AC","ac",4), new K("⌫","del",5), new K("(","(",2), new K(")",")",2), new K("÷","/",1),
        new K("7","7",0), new K("8","8",0), new K("9","9",0), new K("%","%",1), new K("×","*",1),
        new K("4","4",0), new K("5","5",0), new K("6","6",0), new K("xʸ","^",1), new K("−","-",1),
        new K("1","1",0), new K("2","2",0), new K("3","3",0), new K("√","sqrt(",2), new K("+","+",1),
        new K("±","neg",5), new K("0","0",0), new K(".",".",0), new K("ANS","ans",5), new K("=","eq",3),
        new K("ƒx","page",5), new K("π","π",2), new K("e","e",2), new K("M+","mplus",5), new K("MR","mr",5)
    };
    final K[] scik = new K[]{
        new K("2nd","second",5),
        new K("sin","sin(",2).alt("sin⁻¹","asin("),
        new K("cos","cos(",2).alt("cos⁻¹","acos("),
        new K("tan","tan(",2).alt("tan⁻¹","atan("),
        new K("⌫","del",5),
        new K("ln","ln(",2).alt("log₂","log2("),
        new K("log","log(",2).alt("10ˣ","pow10("),
        new K("eˣ","exp(",2), new K("x²","sq",2), new K("x³","cube",2),
        new K("1/x","inv",2), new K("∛","cbrt(",2), new K("n!","!",2), new K("|x|","abs(",2), new K("mod"," mod ",1),
        new K("⌊x⌋","floor(",2), new K("⌈x⌉","ceil(",2), new K("rnd","round(",2), new K("(","(",2), new K(")",")",2),
        new K("MC","mc",5), new K("M+","mplus",5), new K("MR","mr",5), new K("ANS","ans",5), new K("=","eq",3),
        new K("123","page",5), new K("π","π",2), new K("τ","τ",2), new K("×10ˣ","eexp",2), new K("AC","ac",4)
    };

    final class Keys extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF[] rects;
        int pressed = -1; boolean landscape;
        final int[] loc = new int[2];
        AccessibilityNodeProvider acc;
        final Runnable rep = new Runnable(){ public void run(){ if (pressed>=0) { calc.del(); refreshDisplay(); postDelayed(this, 55); } } };
        Keys(Context c){ super(c); setContentDescription("Клавиши калькулятора"); }

        int cols(){ return landscape ? 10 : 5; }
        K key(int i) {
            if (landscape) { int row=i/10, col=i%10; return col<5 ? scik[row*5+col] : basic[row*5+col-5]; }
            return sci ? scik[i] : basic[i];
        }
        String labelOf(K k){ return (second && k.al != null) ? k.al : k.l; }
        String actionOf(K k){ return (second && k.aa != null) ? k.aa : k.a; }
        void layoutKeys() {
            int w=getWidth(), h=getHeight(), C=cols(), n=C*6;
            if (rects == null || rects.length != n) {
                rects = new RectF[n];
                for (int i=0;i<n;i++) rects[i] = new RectF();
            }
            float g = dp(5), cw = (w - g*(C+1))/C, ch = (h - g*7)/6f;
            for (int i=0;i<n;i++) {
                int row=i/C, col=i%C;
                float l = g + col*(cw+g), t = g + row*(ch+g);
                rects[i].set(l, t, l+cw, t+ch);
            }
        }
        RectF rect(int i) { if (rects == null) layoutKeys(); return rects[i]; }
        void invalidateKey(int i) {
            if (i < 0) return;
            RectF q = rect(i);
            invalidate((int)Math.floor(q.left)-1, (int)Math.floor(q.top)-1,
                       (int)Math.ceil(q.right)+1, (int)Math.ceil(q.bottom)+1);
        }
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){ landscape = w > h*1.25f; layoutKeys(); }
        @Override protected void onDetachedFromWindow(){ removeCallbacks(rep); pressed=-1; super.onDetachedFromWindow(); }
        @Override protected void onDraw(Canvas c) {
            if (rects == null) layoutKeys();
            int n = rects.length;
            p.setTextAlign(Paint.Align.CENTER);
            for (int i=0;i<n;i++) {
                RectF q = rects[i];
                if (c.quickReject(q)) continue;
                p.setColor(th.bg);
                c.drawRect(q.left-dp(3), q.top-dp(3), q.right+dp(3), q.bottom+dp(3), p);
                K k = key(i);
                boolean alt = second && k.al != null;
                String label = labelOf(k);
                float rad = dp(13);
                if (k.t==3) {
                    p.setShader(new LinearGradient(q.left, q.top, q.right, q.bottom, th.accent, th.accent2, Shader.TileMode.CLAMP));
                    c.drawRoundRect(q, rad, rad, p); p.setShader(null);
                    if (i==pressed) { p.setColor(0x40FFFFFF); c.drawRoundRect(q, rad, rad, p); }
                } else {
                    int bg = k.t==0 ? th.key : th.keyAlt;
                    if (k.t==4) bg = th.dark ? 0xFF2A1620 : 0xFFF6DCD8;
                    if (i==pressed) bg = th.dark ? 0xFF2E3A50 : 0xFFCFC6B4;
                    p.setColor(bg); c.drawRoundRect(q, rad, rad, p);
                    if (k.a.equals("second") && second) { p.setColor(th.accent); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.5f)); c.drawRoundRect(q,rad,rad,p); p.setStyle(Paint.Style.FILL); }
                }
                int fg;
                if (k.t==3) fg = 0xFF0A0D13;
                else if (k.t==4) fg = th.danger;
                else if (k.t==1) fg = th.op;
                else if (k.t==2) fg = th.fn;
                else if (k.t==5) fg = th.mem;
                else fg = th.text;
                p.setColor(fg);
                p.setTypeface(k.t==0||k.t==3 ? tfBold : tfReg);
                float ts = Math.min(q.height()*0.36f, dp(k.t==0?24:16));
                p.setTextSize(ts);
                while (p.measureText(label) > q.width()-dp(10) && ts > dp(8)) { ts -= dp(0.5f); p.setTextSize(ts); }
                c.drawText(label, q.centerX(), q.centerY() + ts*0.36f, p);
                if (k.al != null && !alt) {
                    p.setTextSize(dp(8)); p.setColor(th.dim);
                    c.drawText(k.al, q.centerX(), q.top + dp(11), p);
                }
            }
        }
        int hit(float x,float y) {
            if (rects == null) layoutKeys();
            for (int i=0;i<rects.length;i++) if (rects[i].contains(x,y)) return i;
            return -1;
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            float x=e.getX(), y=e.getY();
            if (e.getActionMasked()==MotionEvent.ACTION_DOWN) {
                int old = pressed;
                pressed = hit(x,y);
                if (pressed>=0) {
                    String a = actionOf(key(pressed));
                    act(a);
                    if (a.equals("del")) postDelayed(rep, 380);
                }
                invalidateKey(old); invalidateKey(pressed);
            } else if (e.getActionMasked()==MotionEvent.ACTION_UP || e.getActionMasked()==MotionEvent.ACTION_CANCEL) {
                removeCallbacks(rep);
                int old = pressed; pressed = -1;
                invalidateKey(old);
            }
            return true;
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("c.a.Keys");
            info.setText(sci ? "Научная панель" : "Основная панель");
        }
        @Override public AccessibilityNodeProvider getAccessibilityNodeProvider() {
            if (acc == null) acc = new AccessibilityNodeProvider() {
                @Override public AccessibilityNodeInfo createAccessibilityNodeInfo(int id) {
                    if (rects == null) layoutKeys();
                    int n = rects.length;
                    if (id == HOST_VIEW_ID) {
                        AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(Keys.this);
                        Keys.this.onInitializeAccessibilityNodeInfo(info);
                        for (int i=0;i<n;i++) info.addChild(Keys.this, i);
                        return info;
                    }
                    if (id<0||id>=n) return null;
                    K k = key(id);
                    RectF q = rects[id];
                    getLocationOnScreen(loc);
                    AccessibilityNodeInfo info = AccessibilityNodeInfo.obtain(Keys.this, id);
                    info.setPackageName(getContext().getPackageName());
                    info.setClassName("android.widget.Button");
                    info.setText(labelOf(k));
                    info.setContentDescription(spoken(k.a, labelOf(k)));
                    info.setClickable(true); info.setEnabled(true); info.setVisibleToUser(true);
                    info.setBoundsInParent(new Rect((int)q.left,(int)q.top,(int)q.right,(int)q.bottom));
                    info.setBoundsInScreen(new Rect((int)q.left+loc[0],(int)q.top+loc[1],(int)q.right+loc[0],(int)q.bottom+loc[1]));
                    info.setParent(Keys.this);
                    info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);
                    return info;
                }
                @Override public boolean performAction(int id, int action, Bundle args) {
                    if (rects == null) layoutKeys();
                    if (action == AccessibilityNodeInfo.ACTION_CLICK && id>=0 && id<rects.length) {
                        act(actionOf(key(id)));
                        return true;
                    }
                    return false;
                }
                @Override public List<AccessibilityNodeInfo> findAccessibilityNodeInfosByText(String text, int id) {
                    ArrayList<AccessibilityNodeInfo> out = new ArrayList<AccessibilityNodeInfo>();
                    if (text == null) return out;
                    if (rects == null) layoutKeys();
                    String q = text.toLowerCase(Locale.ROOT);
                    for (int i=0;i<rects.length;i++) {
                        if (labelOf(key(i)).toLowerCase(Locale.ROOT).contains(q)) {
                            AccessibilityNodeInfo ni = createAccessibilityNodeInfo(i);
                            if (ni != null) out.add(ni);
                        }
                    }
                    return out;
                }
            };
            return acc;
        }
    }

    final class HistAdapter extends BaseAdapter {
        final ArrayList<Rec> view = new ArrayList<Rec>();
        void rebuild(String q) {
            view.clear();
            String s = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
            for (int i=0;i<hist.size();i++) {
                Rec r = hist.get(i);
                if (s.isEmpty()) { view.add(r); continue; }
                if (r.low == null) r.low = (r.e + " " + r.r).toLowerCase(Locale.ROOT);
                if (r.low.contains(s)) view.add(r);
            }
            emptyView.setText(hist.isEmpty()
                ? "История пуста.\nНажмите = чтобы сохранить вычисление."
                : "Ничего не найдено по запросу «" + q + "».");
            notifyDataSetChanged();
            syncCount();
        }
        public int getCount(){ return view.size(); }
        public Object getItem(int i){ return view.get(i); }
        public long getItemId(int i){ return i; }
        public View getView(int i, View cv, ViewGroup parent) {
            LinearLayout row;
            TextView e, r, t, del;
            if (cv instanceof LinearLayout) {
                row = (LinearLayout) cv;
                LinearLayout col = (LinearLayout) row.getChildAt(0);
                e = (TextView) col.getChildAt(0); r = (TextView) col.getChildAt(1); t = (TextView) col.getChildAt(2);
                del = (TextView) row.getChildAt(1);
            } else {
                row = new LinearLayout(A.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(dp(12), dp(9), dp(8), dp(9));
                LinearLayout col = new LinearLayout(A.this);
                col.setOrientation(LinearLayout.VERTICAL);
                e = new TextView(A.this); e.setTextSize(12); e.setTypeface(tfMono); e.setSingleLine(true);
                r = new TextView(A.this); r.setTextSize(19); r.setTypeface(tfMono); r.setSingleLine(true);
                t = new TextView(A.this); t.setTextSize(10);
                e.setTextColor(th.dim); r.setTextColor(th.text); t.setTextColor(th.dim);
                col.addView(e); col.addView(r); col.addView(t);
                del = new TextView(A.this); del.setText("✕"); del.setTextSize(16); del.setGravity(Gravity.CENTER);
                del.setPadding(dp(14), dp(8), dp(14), dp(8));
                del.setTextColor(th.danger);
                del.setContentDescription("Удалить запись");
                GradientDrawable dn = new GradientDrawable();
                dn.setColor(th.key); dn.setCornerRadius(dp(10));
                GradientDrawable dpr = new GradientDrawable();
                dpr.setColor(th.keyAlt); dpr.setCornerRadius(dp(10)); dpr.setStroke(dp(1), th.danger);
                StateListDrawable ds = new StateListDrawable();
                ds.addState(new int[]{android.R.attr.state_pressed}, dpr);
                ds.addState(new int[]{}, dn);
                del.setBackground(ds);
                row.addView(col, new LinearLayout.LayoutParams(0,-2,1f));
                row.addView(del, new LinearLayout.LayoutParams(-2,-1));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(th.surf); bg.setCornerRadius(dp(12)); bg.setStroke(dp(1), th.line);
                row.setBackground(bg);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,-2);
                lp.setMargins(dp(10), dp(4), dp(10), dp(4));
                row.setLayoutParams(lp);
            }
            final Rec rec = view.get(i);
            if (rec.time == null) rec.time = DateFormat.getTimeFormat(A.this).format(new Date(rec.t));
            e.setText(rec.e);
            r.setText("= " + rec.r);
            t.setText(rec.time);
            del.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
                feedback();
                undoHist = new ArrayList<Rec>(hist); undoExpr = null;
                hist.remove(rec); histChanged(); rebuild(search.getText().toString()); refresh(); saveSoon();
                toast("Запись удалена — можно отменить");
            }});
            return row;
        }
    }

    void ensureHistory() {
        if (histBuilt) return;
        histBuilt = true;

        histPanel = new LinearLayout(this);
        histPanel.setOrientation(LinearLayout.VERTICAL);
        histPanel.setBackgroundColor(th.bg);
        histPanel.setPadding(0, dp(6), 0, dp(6));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setPadding(dp(10), 0, dp(10), dp(6));
        search = new EditText(this);
        search.setHint("Поиск по истории");
        search.setSingleLine(true);
        search.setTextSize(14);
        search.setTextColor(th.text);
        search.setHintTextColor(th.dim);
        search.setPadding(dp(12), dp(8), dp(12), dp(8));
        search.setContentDescription("Поиск по истории");
        GradientDrawable sb = new GradientDrawable();
        sb.setColor(th.surf); sb.setCornerRadius(dp(12)); sb.setStroke(dp(1), th.line);
        search.setBackground(sb);
        TextView close = new TextView(this);
        close.setText("✕"); close.setTextSize(18); close.setTextColor(th.dim); close.setGravity(Gravity.CENTER);
        close.setPadding(dp(16), dp(6), dp(10), dp(6));
        close.setContentDescription("Закрыть историю");
        close.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ feedback(); toggleHistory(); }});
        head.addView(search, new LinearLayout.LayoutParams(0,-2,1f));
        head.addView(close, new LinearLayout.LayoutParams(-2,-2));

        list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(0);
        GradientDrawable hit = new GradientDrawable();
        hit.setColor(th.press); hit.setCornerRadius(dp(12)); hit.setStroke(dp(2), th.accent);
        StateListDrawable selector = new StateListDrawable();
        selector.addState(new int[]{android.R.attr.state_pressed}, hit);
        selector.addState(new int[]{android.R.attr.state_focused}, hit);
        selector.addState(new int[]{}, new GradientDrawable());
        list.setSelector(selector);
        list.setDrawSelectorOnTop(true);
        list.setVerticalScrollBarEnabled(true);
        if (Build.VERSION.SDK_INT >= 29) {
            GradientDrawable thumb = new GradientDrawable();
            thumb.setColor(th.accent); thumb.setCornerRadius(dp(3)); thumb.setSize(dp(5), dp(40));
            list.setVerticalScrollbarThumbDrawable(thumb);
        }
        emptyView = new TextView(this);
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setTextSize(13);
        emptyView.setTextColor(th.dim);
        emptyView.setPadding(dp(24), dp(24), dp(24), dp(24));

        adapter = new HistAdapter();
        list.setAdapter(adapter);
        list.setEmptyView(emptyView);
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener(){
            public void onItemClick(android.widget.AdapterView<?> a, View v, int i, long id){
                feedback();
                Rec r = (Rec) adapter.getItem(i);
                String val = r.r.replace('\u2009',' ').replace('−','-');
                if (val.indexOf('∞')>=0 || val.contains("не определено")) { toast("Это значение нельзя подставить"); return; }
                calc.ins(val);
                toggleHistory();
            }
        });
        list.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener(){
            public boolean onItemLongClick(android.widget.AdapterView<?> a, View v, int i, long id){
                final Rec r = (Rec) adapter.getItem(i);
                PopupMenu m = new PopupMenu(A.this, v);
                m.getMenu().add("Копировать результат");
                m.getMenu().add("Копировать выражение");
                m.getMenu().add("Вставить выражение");
                m.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener(){
                    public boolean onMenuItemClick(android.view.MenuItem it){
                        String t = String.valueOf(it.getTitle());
                        if (t.equals("Копировать результат")) copy(r.r.replace('\u2009',' '), "Результат");
                        else if (t.equals("Копировать выражение")) copy(r.e, "Выражение");
                        else { calc.ins(r.e); toggleHistory(); }
                        return true;
                    }
                });
                m.show();
                return true;
            }
        });

        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setPadding(dp(14), dp(6), dp(14), 0);
        countLbl = new TextView(this); countLbl.setTextSize(12); countLbl.setTextColor(th.dim);
        countLbl.setText(hist.size() + " записей");
        undoBtn = new TextView(this); undoBtn.setText("ОТМЕНИТЬ"); undoBtn.setTextSize(12);
        undoBtn.setTextColor(th.accent2); undoBtn.setPadding(dp(14), dp(6), dp(14), dp(6));
        undoBtn.setVisibility(undoShown ? View.VISIBLE : View.GONE);
        undoBtn.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){ feedback(); undo(); }});
        TextView clear = new TextView(this);
        clear.setText("ОЧИСТИТЬ"); clear.setTextSize(12); clear.setTextColor(th.danger);
        clear.setPadding(dp(14), dp(6), dp(6), dp(6));
        clear.setOnClickListener(new View.OnClickListener(){ public void onClick(View v){
            if (hist.isEmpty()) return;
            feedback();
            undoHist = new ArrayList<Rec>(hist); undoExpr = null;
            hist.clear(); histChanged(); adapter.rebuild(""); refresh(); saveSoon();
            toast("История очищена — можно отменить");
        }});
        foot.addView(countLbl, new LinearLayout.LayoutParams(0,-2,1f));
        foot.addView(undoBtn); foot.addView(clear);

        histPanel.addView(head, new LinearLayout.LayoutParams(-1,-2));
        histPanel.addView(list, new LinearLayout.LayoutParams(-1,0,1f));
        histPanel.addView(emptyView, new LinearLayout.LayoutParams(-1,0,1f));
        histPanel.addView(foot, new LinearLayout.LayoutParams(-1,-2));

        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){ adapter.rebuild(s.toString()); }
        });

        stack.addView(histPanel, new FrameLayout.LayoutParams(-1,-1));
        histPanel.setVisibility(View.GONE);
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (histOpen && search != null && search.hasFocus()) return super.onKeyDown(code, e);
        if (e.isCtrlPressed()) {
            if (code == KeyEvent.KEYCODE_C) {
                Double v = calc.evaluated ? Double.valueOf(calc.ans) : calc.value();
                if (v != null) copy(calc.plain(v.doubleValue()), "Результат");
                return true;
            }
            if (code == KeyEvent.KEYCODE_V) { paste(); return true; }
        }
        int u = e.getUnicodeChar();
        if (u >= '0' && u <= '9') { act(String.valueOf((char)u)); return true; }
        if (u=='.' || u==',') { act("."); return true; }
        if (u=='+'||u=='-'||u=='*'||u=='/'||u=='^'||u=='%'||u=='('||u==')'||u=='!') { act(String.valueOf((char)u)); return true; }
        if ((u>='a'&&u<='z')||(u>='A'&&u<='Z')) { act(String.valueOf((char)u).toLowerCase(Locale.ROOT)); return true; }
        if (u==' ') { act(" "); return true; }
        if (code==KeyEvent.KEYCODE_ENTER || code==KeyEvent.KEYCODE_NUMPAD_ENTER || u=='=') { act("eq"); return true; }
        if (code==KeyEvent.KEYCODE_DEL) { act("del"); return true; }
        if (code==KeyEvent.KEYCODE_ESCAPE) { act("ac"); return true; }
        if (code==KeyEvent.KEYCODE_DPAD_LEFT && calc.cur>0) { calc.cur--; disp.invalidate(); return true; }
        if (code==KeyEvent.KEYCODE_DPAD_RIGHT && calc.cur<calc.ex.length()) { calc.cur++; disp.invalidate(); return true; }
        return super.onKeyDown(code, e);
    }
}