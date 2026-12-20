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

static final int MAXEX = 1024;
static final int MAXHIST = 300;

static final MathContext MC10 = new MathContext(10, RoundingMode.HALF_UP);
static final MathContext MC12 = new MathContext(12, RoundingMode.HALF_UP);
static final MathContext MC15 = new MathContext(15, RoundingMode.HALF_UP);
static MathContext mc(int p) { return p == 10 ? MC10 : (p == 15 ? MC15 : MC12); }

// Подбор кегля: пропорция вместо перебора, максимум 4 замера.
// Итоговая ширина отдаётся в fitW — вызывающему не нужно мерить снова.
static float fitW;
static float fit(Paint p, String s, float avail, float ts, float min) {
    p.setTextSize(ts);
    float w = p.measureText(s);
    if (w <= avail || w <= 0f) { fitW = w; return ts; }
    float t = Math.max(min, ts * avail / w);
    p.setTextSize(t);
    w = p.measureText(s);
    for (int k = 0; k < 2 && t > min && w > avail; k++) {
        t = Math.max(min, t * 0.96f);
        p.setTextSize(t);
        w = p.measureText(s);
    }
    fitW = w;
    return t;
}

static int mix(int a, int b, float t) {
    int ar=(a>>16)&255, ag=(a>>8)&255, ab=a&255;
    int br=(b>>16)&255, bg=(b>>8)&255, bb=b&255;
    return 0xFF000000
        | ((int)(ar+(br-ar)*t)<<16)
        | ((int)(ag+(bg-ag)*t)<<8)
        | (int)(ab+(bb-ab)*t);
}

static final class Theme {
    int bg, surf, key, keyAlt, text, dim, accent, accent2, op, fn, danger, warn, mem, line, press;
    int kOp, kFn, kMem, kDel, kWarn, kDigitHot;
    int kOpHot, kFnHot, kMemHot, kDelHot, kWarnHot;
    boolean dark;
    Theme(boolean d) {
        dark = d;
        if (d) {
            bg=0xFF0A0D13; surf=0xFF121722; key=0xFF1A2130; keyAlt=0xFF222B3D;
            text=0xFFE9EEF7; dim=0xFF7C879B; accent=0xFFFFB020; accent2=0xFFFF4D9D;
            op=0xFF3ED9C4; fn=0xFF7FA6FF; danger=0xFFFF5A6E; warn=0xFFFF8A5C;
            mem=0xFFC792EA; line=0xFF232C3D; press=0x40FFB020;
            kDigitHot=0xFF2E3A50;
        } else {
            bg=0xFFF2EFE8; surf=0xFFFFFFFF; key=0xFFE9E4D9; keyAlt=0xFFDCD5C6;
            text=0xFF14181F; dim=0xFF5E6675; accent=0xFFB26A05; accent2=0xFFC2185B;
            op=0xFF0E7C6B; fn=0xFF2B4FA8; danger=0xFFC0392B; warn=0xFFC25A2B;
            mem=0xFF6A3AB2; line=0xFFD6CFC0; press=0x40B26A05;
            kDigitHot=0xFFCFC6B4;
        }
        kOp   = mix(key, op,     0.15f); kOpHot   = mix(key, op,     0.36f);
        kFn   = mix(key, fn,     0.15f); kFnHot   = mix(key, fn,     0.36f);
        kMem  = mix(key, mem,    0.15f); kMemHot  = mix(key, mem,    0.36f);
        kDel  = mix(key, danger, 0.17f); kDelHot  = mix(key, danger, 0.38f);
        kWarn = mix(key, warn,   0.16f); kWarnHot = mix(key, warn,   0.38f);
    }
}

// Исключение как поток управления: стектрейс не нужен и не заполняется.
static final class CalcError extends Exception {
    CalcError(String m) { super(m, null, false, false); }
}

// Один экземпляр на весь калькулятор: reset вместо аллокации на каждое нажатие.
static final class Parser {
    String s; int i; boolean deg, pct; double ans, mem;
    Parser reset(String s, boolean deg, double ans, double mem) {
        this.s=s; this.deg=deg; this.ans=ans; this.mem=mem; i=0; pct=false; return this;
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
        if (eat('^')) {
            boolean outer = pct;            // процент в показателе не течёт наружу
            double e = unary();
            pct = outer;
            b = Math.pow(b, e);
            if (Double.isNaN(b)) throw dom();
        }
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
        if (c=='(') {
            i++;
            boolean outer = pct;            // вложенный разбор не выставляет процент наружу
            double v = add();
            pct = outer;
            if(!eat(')')) throw new CalcError("Незакрытая скобка");
            return v;
        }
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
            boolean outer = pct;            // то же для аргумента функции
            double a = add();
            pct = outer;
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
    // одно приведение вместо Math.rint + приведение
    if (Math.abs(v) < 1e15) {
        long n = (long) v;
        if (v == n) { String s = Long.toString(n); return group ? group(s) : s; }
    }
    // valueOf берёт короткую десятичную запись, а не точную двоичную дробь:
    // new BigDecimal(0.1) разворачивает ~55 знаков вместо одного
    BigDecimal b = BigDecimal.valueOf(v).round(mc(prec)).stripTrailingZeros();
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
    final StringBuilder ex = new StringBuilder();
    final Parser P = new Parser();              // переиспользуется, ноль аллокаций на разбор
    int cur = 0;
    double ans = 0, mem = 0;
    boolean deg = true, evaluated = false, group = true;
    int prec = 12;
    boolean overflow = false;
    String err = null, result = null, prevLine = null, prevSrc = null;
    private String txt;

    String text() { if (txt == null) txt = ex.toString(); return txt; }
    private void touch() { txt = null; prevSrc = null; }

    void setExpr(String s) {
        ex.setLength(0);
        if (s != null) ex.append(s.length() > MAXEX ? s.substring(0, MAXEX) : s);
        cur = ex.length();
        touch();
    }
    String plain(double v) { return fmt(v, prec, false).replace('−','-'); }

    // Полное round-trip представление для продолжения расчёта:
    // округлённое отображаемое значение теряло точность.
    String chain(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return plain(v);
        if (Math.abs(v) < 1e15) { long n=(long)v; if (v==n) return Long.toString(n); }
        return Double.toString(v);
    }
    void startNew() { ex.setLength(0); cur=0; evaluated=false; result=null; touch(); }

    void ins(String s) {
        if (evaluated) startNew();
        int room = MAXEX - ex.length();
        if (room <= 0) { overflow = true; return; }
        if (s.length() > room) { s = s.substring(0, room); overflow = true; }
        if (s.equals(".")) {
            int a = cur; while (a>0 && (Character.isDigit(ex.charAt(a-1)) || ex.charAt(a-1)=='.')) a--;
            int b = cur; while (b<ex.length() && (Character.isDigit(ex.charAt(b)) || ex.charAt(b)=='.')) b++;
            String seg = ex.substring(a,b);
            if (seg.indexOf('.') >= 0) return;
            if (seg.isEmpty()) s = "0.";
        }
        ex.insert(cur, s); cur += s.length(); err=null; touch();
    }
    void insOp(String s) {
        if (evaluated) { setExpr(chain(ans)); evaluated=false; result=null; }
        if (ex.length() + s.length() > MAXEX) { overflow = true; return; }
        ex.insert(cur, s); cur += s.length(); err=null; touch();
    }
    void del() {
        if (evaluated) { setExpr(chain(ans)); evaluated=false; result=null; }
        if (cur>0) { ex.deleteCharAt(cur-1); cur--; }
        err=null; touch();
    }
    void negate() {
        // после '=' отрицаем результат, а не выбрасываем его
        if (evaluated) { setExpr(chain(ans)); evaluated=false; result=null; }
        String s = text();
        if (s.startsWith("-(") && s.endsWith(")")) setExpr(s.substring(2, s.length()-1));
        else if (s.isEmpty()) { ex.setLength(0); ex.append("-"); cur=1; touch(); }
        else { ex.setLength(0); ex.append("-(").append(s).append(")"); cur=ex.length(); touch(); }
        err=null;
    }
    void inv() {
        String s = evaluated ? chain(ans) : text();
        ex.setLength(0);
        if (s.isEmpty()) ex.append("1/(");
        else ex.append("1/(").append(s).append(")");
        cur = ex.length();
        evaluated=false; result=null; err=null; touch();
    }
    String norm() {
        String s = text()
            .replace('×','*').replace('÷','/').replace('−','-').replace('–','-')
            .replace("π","pi").replace("τ","tau").replace("√","sqrt").replace("∛","cbrt")
            .replace(',','.').replace('\u2009',' ');
        int open=0;
        for (int k=0;k<s.length();k++) { char c=s.charAt(k); if(c=='(') open++; else if(c==')'&&open>0) open--; }
        if (open <= 0) return s;                // закрывать нечего — без аллокаций
        StringBuilder b = new StringBuilder(s);
        while (open-- > 0) b.append(')');
        return b.toString();
    }
    Double value() {
        String s = norm();
        if (s.trim().isEmpty()) return null;
        try { return P.reset(s, deg, ans, mem).parse(); }
        catch (CalcError e) { err = e.getMessage(); return null; }
        catch (Exception e) { err = "Ошибка выражения"; return null; }
    }
    void preview() {
        if (evaluated || ex.length()==0) { prevLine=null; prevSrc=null; return; }
        String s = text();
        if (s.equals(prevSrc)) return;
        prevSrc = s;
        prevLine = null;
        // оборванное бинарным оператором или открытой скобкой выражение
        // значения не даст — разбор не запускаем
        int k = s.length()-1;
        while (k>=0 && Character.isWhitespace(s.charAt(k))) k--;
        if (k>=0) {
            char c = s.charAt(k);
            if (c=='+'||c=='-'||c=='−'||c=='*'||c=='×'||c=='/'||c=='÷'||c=='^'||c=='(') return;
            if (k>=2 && s.regionMatches(true, k-2, "mod", 0, 3)) return;
        }
        String save = err;
        Double v = value();
        err = save;
        if (v != null) {
            String f = fmt(v, prec, group);
            if (!f.equals(s)) prevLine = "= " + f;
        }
    }
}

static final class Rec {
    final String e, r; final long t; String time, low, rLine;
    Rec(String e,String r,long t){ this.e=e; this.r=r; this.t=t; }
}

SharedPreferences sp;
Theme th;
Calc calc = new Calc();
ArrayList<Rec> hist = new ArrayList<Rec>();
// отмена переживает пересоздание Activity при смене темы: тут только данные, не View
static ArrayList<Rec> undoHist = null;
static String undoExpr = null;
String histCache = null;
boolean sci = false, second = false, sound = true, histOpen = false, undoShown = false, histBuilt = false;
int lastCount = -1;
Typeface tfReg, tfBold, tfMono;
AccessibilityManager am;
java.text.DateFormat timeFmt;
final Date stamp = new Date();
Rec menuRec;                                    // null → меню дисплея, иначе запись истории

Bar bar; Options opt; Display disp; Keys keys;
LinearLayout root, histPanel; FrameLayout stack;
ListView list; HistAdapter adapter; EditText search; TextView emptyView, undoBtn, countLbl;

final Runnable flush = new Runnable(){ public void run(){ save(); } };

// Один слушатель на три кнопки истории: адресат определяется по id view.
final View.OnClickListener click = new View.OnClickListener(){ public void onClick(View v){
    feedback();
    int id = v.getId();
    if (id == 1) toggleHistory();
    else if (id == 2) undo();
    else clearHist();
}};

// Одно меню на дисплей и на запись истории — вместо двух одинаковых построителей.
final PopupMenu.OnMenuItemClickListener menuClick = new PopupMenu.OnMenuItemClickListener(){
    public boolean onMenuItemClick(android.view.MenuItem it) {
        String t = String.valueOf(it.getTitle());
        Rec r = menuRec;
        if (t.startsWith("Копировать результат")) {
            if (r != null) copy(r.r.replace('\u2009',' '), "Результат");
            else {
                Double v = calc.evaluated ? Double.valueOf(calc.ans) : calc.value();
                if (v != null) copy(calc.plain(v.doubleValue()), "Результат"); else toast("Нет результата");
            }
        } else if (t.startsWith("Копировать выражение")) copy(r != null ? r.e : calc.text(), "Выражение");
        else if (t.startsWith("Вставить")) {
            if (r != null) { calc.ins(r.e); warnOverflow(); toggleHistory(); } else paste();
        } else act("ac");
        menuRec = null;
        return true;
    }
};

void showMenu(View anchor, Rec r) {
    if (!anchor.isAttachedToWindow()) return;
    menuRec = r;
    PopupMenu m = new PopupMenu(this, anchor);
    m.getMenu().add("Копировать результат");
    m.getMenu().add("Копировать выражение");
    m.getMenu().add(r == null ? "Вставить" : "Вставить выражение");
    if (r == null) m.getMenu().add("Очистить (AC)");
    m.setOnMenuItemClickListener(menuClick);
    m.show();
}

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
    getWindow().setBackgroundDrawable(null);    // root непрозрачен: минус лишний fill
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
    if (sp.getBoolean("histOpen", false)) toggleHistory();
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
@Override public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    applyOrientation(c);
    opt.invalidate();
}
@Override protected void onPause() { super.onPause(); save(); }
@Override protected void onDestroy() { root.removeCallbacks(flush); super.onDestroy(); }

void histChanged() { histCache = null; }
void histSync() {
    if (histBuilt && histOpen) adapter.rebuild(search.getText().toString());
}
void saveSoon() { root.removeCallbacks(flush); root.postDelayed(flush, 900); }
void save() {
    root.removeCallbacks(flush);
    if (histCache == null) {
        StringBuilder sb = new StringBuilder();
        for (int k=0;k<hist.size();k++) { Rec r=hist.get(k); sb.append(r.e).append('\u0001').append(r.r).append('\u0001').append(r.t).append('\n'); }
        histCache = sb.toString();
    }
    sp.edit().putString("ex", calc.text()).putInt("cur", calc.cur)
        .putString("ans", String.valueOf(calc.ans)).putString("mem", String.valueOf(calc.mem))
        .putBoolean("deg", calc.deg).putBoolean("group", calc.group).putInt("prec", calc.prec)
        .putBoolean("dark", th.dark).putBoolean("sound", sound).putBoolean("sci", sci)
        .putBoolean("second", second).putBoolean("histOpen", histOpen)
        .putString("hist", histCache).apply();
}
void load() {
    calc.setExpr(sp.getString("ex",""));
    calc.cur = Math.min(sp.getInt("cur",0), calc.ex.length());
    calc.ans = dbl(sp.getString("ans","0"));
    calc.mem = dbl(sp.getString("mem","0"));
    calc.deg = sp.getBoolean("deg", true);
    calc.group = sp.getBoolean("group", true);
    calc.prec = sp.getInt("prec", 12);
    sound = sp.getBoolean("sound", true);
    sci = sp.getBoolean("sci", false);
    second = sp.getBoolean("second", false);
    String h = sp.getString("hist","");
    int p = 0;
    while (p < h.length() && hist.size() < MAXHIST) {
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
void warnOverflow() {
    if (!calc.overflow) return;
    calc.overflow = false;
    toast("Предел длины выражения — лишнее отброшено");
}

void act(String a) {
    feedback();
    boolean commit = false;
    int scope = 0;                       // 0 дисплей · 1 плюс строка состояния · 2 всё
    if (a.equals("del")) calc.del();
    else if (a.equals("ac")) { undoExpr = calc.text(); undoHist = null; calc.startNew(); calc.err=null; }
    else if (a.equals("eq")) { equals(); return; }
    else if (a.equals("page")) { sci = !sci; second = false; commit = true; scope = 2; }
    else if (a.equals("second")) { second = !second; commit = true; scope = 2; }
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
    else if (a.equals("mr")) calc.ins(calc.chain(calc.mem));
    else if (a.equals("mc")) { calc.mem = 0; toast("Память очищена"); commit = true; scope = 1; }
    else if (a.equals("+")||a.equals("-")||a.equals("*")||a.equals("/")||a.equals("^")
          ||a.equals("%")||a.equals("!")||a.equals(" mod ")) calc.insOp(a);
    else calc.ins(a);
    warnOverflow();
    if (scope == 2) refresh(); else if (scope == 1) refreshChrome(); else refreshDisplay();
    if (commit) saveSoon();
}

void equals() {
    String src = calc.text();
    if (src.trim().isEmpty()) { refreshDisplay(); return; }
    calc.err = null;
    Double v = calc.value();
    if (v == null) { if (calc.err==null) calc.err="Ошибка выражения"; refreshDisplay(); return; }
    calc.ans = v.doubleValue();
    calc.result = fmt(calc.ans, calc.prec, calc.group);
    calc.evaluated = true;
    if (!src.equals(calc.result)) {
        hist.add(0, new Rec(src, calc.result, System.currentTimeMillis()));
        while (hist.size() > MAXHIST) hist.remove(hist.size()-1);
        histChanged();
        histSync();
    }
    if (am != null && am.isEnabled()) disp.announceForAccessibility(calc.result);
    refreshResult();
    saveSoon();
}

void refreshDisplay() { calc.preview(); syncUndo(); disp.invalidate(); }
void refreshResult() { calc.prevSrc = null; calc.preview(); syncUndo(); syncCount(); disp.invalidate(); }
void refreshChrome() { calc.prevSrc = null; calc.preview(); syncUndo(); syncCount(); bar.invalidate(); disp.invalidate(); }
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
    if (undoHist != null) { hist.clear(); hist.addAll(undoHist); undoHist = null; histChanged(); histSync(); }
    if (undoExpr != null) { calc.setExpr(undoExpr); calc.evaluated=false; calc.result=null; undoExpr = null; }
    refresh(); saveSoon();
}
void clearHist() {
    if (hist.isEmpty()) return;
    undoHist = new ArrayList<Rec>(hist); undoExpr = null;
    hist.clear(); histChanged(); histSync(); refresh(); saveSoon();
    toast("История очищена — можно отменить");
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
        if (t != null) { calc.ins(t.toString().trim()); warnOverflow(); refreshDisplay(); }
    }
}
void toggleHistory() {
    if (!histOpen && !histBuilt) ensureHistory();
    histOpen = !histOpen;
    histPanel.setVisibility(histOpen ? View.VISIBLE : View.GONE);
    keys.setVisibility(histOpen ? View.GONE : View.VISIBLE);
    if (histOpen) adapter.rebuild(search.getText().toString());
    refresh(); saveSoon();
}
void toggleTheme() { th = new Theme(!th.dark); save(); recreate(); }

final class Bar extends View {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF undoR = new RectF();
    String stCache; boolean stDeg, stSecond; double stMem = Double.NaN;
    Bar(Context c){ super(c); setContentDescription("Строка состояния и отмена"); }
    String status() {
        if (stCache == null || stDeg != calc.deg || stSecond != second || stMem != calc.mem) {
            stDeg = calc.deg; stSecond = second; stMem = calc.mem;
            StringBuilder b = new StringBuilder(calc.deg ? "DEG" : "RAD");
            if (calc.mem != 0) b.append("  M=").append(fmt(calc.mem, 6, false));
            if (second) b.append("  2nd");
            stCache = b.toString();
        }
        return stCache;
    }
    @Override protected void onDraw(Canvas c) {
        int w=getWidth(), h=getHeight();
        c.drawColor(th.bg);
        p.setTypeface(tfBold);
        p.setTextSize(dp(15)); p.setTextAlign(Paint.Align.LEFT);
        p.setColor(th.accent); c.drawText("CALC", dp(14), h*0.62f, p);
        p.setColor(th.line); c.drawRect(dp(58), h*0.28f, dp(59), h*0.72f, p);
        p.setTypeface(tfMono); p.setTextSize(dp(11)); p.setColor(th.dim);
        c.drawText(status(), dp(68), h*0.62f, p);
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
        info.setText(status() + (undoShown ? " ОТМЕНИТЬ" : ""));
    }
}

final class Options extends View {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF();
    final Rect nb = new Rect();                 // переиспользуется для узлов доступности
    String[] labCache; boolean[] actCache; int labSig;
    final int[] loc = new int[2];
    AccessibilityNodeProvider acc;
    Options(Context c){ super(c); setContentDescription("Настройки калькулятора"); }
    boolean land() { return keys != null && keys.landscape; }
    // счётчик занимает биты 12..20, поэтому ориентация и 2nd живут выше —
    // прежде они пересекались со счётчиком и чип рисовал устаревшую подпись
    int sig() {
		return (calc.deg?1:0) | (th.dark?2:0) | (sound?4:0) | (calc.group?8:0)
			 | (calc.prec<<4) | (sci?1024:0) | (histOpen?2048:0) | (hist.size()<<12)
			 | (land()?1<<22:0) | (second?1<<23:0);
	}
    String[] labels() {
        int s = sig();
        if (labCache == null || s != labSig) {
            labSig = s;
            boolean L = land();
            labCache = new String[]{
                calc.deg ? "DEG" : "RAD",
                th.dark ? "☾" : "☀",
                sound ? "ЗВУК" : "ТИХО",
                calc.group ? "1 234" : "1234",
                calc.prec + " зн",
                L ? (second ? "1st" : "2nd") : (sci ? "123" : "ƒx"),
                "☰ " + hist.size()
            };
            actCache = new boolean[]{ true, th.dark, sound, calc.group, true, L ? second : sci, histOpen };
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
            case 5: return land() ? "вторая функция" : "панель функций";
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
        feedback();
        if (i==1) { toggleTheme(); return; }
        if (i==0) calc.deg = !calc.deg;
        else if (i==2) sound = !sound;
        else if (i==3) calc.group = !calc.group;
        else if (i==4) calc.prec = calc.prec==10 ? 12 : (calc.prec==12 ? 15 : 10);
        else if (i==5) {
            // в ландшафте обе панели уже видны — чип переключает вторую функцию
            if (land()) second = !second; else { sci = !sci; second = false; }
        }
        else if (i==6) { toggleHistory(); return; }
        if (calc.evaluated && calc.result!=null) calc.result = fmt(calc.ans, calc.prec, calc.group);
        refresh(); saveSoon();
    }
    @Override protected void onDraw(Canvas c) {
        int h=getHeight();
        String[] L = labels(); boolean[] A = actCache;
        float gap = dp(4), cw = (getWidth() - gap*8) / 7f;
        float rad = dp(9), pad = dp(8), tsMax = dp(11), tsMin = dp(7), stroke = dp(1);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(tfBold);
        for (int i=0;i<7;i++) {
            chipRect(i);
            if (c.quickReject(r)) continue;
            p.setColor(th.bg);
            c.drawRect(r.left-gap*0.5f, 0, r.right+gap*0.5f, h, p);
            p.setColor(A[i] ? th.keyAlt : th.key);
            c.drawRoundRect(r, rad, rad, p);
            if (A[i]) {
                p.setColor(th.accent); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(stroke);
                c.drawRoundRect(r, rad, rad, p); p.setStyle(Paint.Style.FILL);
            }
            float ts = fit(p, L[i], cw-pad, tsMax, tsMin);
            p.setColor(A[i] ? th.accent : th.dim);
            c.drawText(L[i], r.centerX(), r.centerY()+ts*0.36f, p);
        }
        p.setColor(th.line); c.drawRect(0, h-1, getWidth(), h, p);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked()!=MotionEvent.ACTION_DOWN) return true;
        float gap=dp(4), cw=(getWidth()-gap*8)/7f, x=e.getX();
        if (x < gap) return true;               // левый отступ — не чип
        int i = (int)((x-gap)/(cw+gap));
        if (i<0||i>6) return true;
        chipRect(i);
        if (x > r.right) return true;           // зазор между чипами
        chip(i);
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
                nb.set((int)r.left,(int)r.top,(int)r.right,(int)r.bottom);
                info.setBoundsInParent(nb);
                nb.offset(loc[0], loc[1]);
                info.setBoundsInScreen(nb);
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
    float off = 0; int downX, downY; long downT; boolean moved, scrolled;
    String drawnMain; int drawnCur = -1;
    final Runnable longPress = new Runnable(){ public void run(){ showMenu(Display.this, null); } };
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
        String main = calc.evaluated ? calc.result : calc.text();
        if (main == null) main = "";
        int caret = Math.min(calc.cur, main.length());
        // ручная прокрутка живёт до изменения текста или каретки
        if (!main.equals(drawnMain) || caret != drawnCur) { scrolled = false; drawnMain = main; drawnCur = caret; }
        float ts = fit(p, main, avail, dp(calc.evaluated ? 34 : 28), dp(15));
        float tw = fitW;
        c.save(); c.clipRect(box);
        float baseY = box.top + (box.height()*0.52f);
        float x;
        if (tw <= avail) { off = 0; x = padR - tw; }
        else {
            if (scrolled) off = Math.max(0, Math.min(off, tw - avail));
            else {
                float caretX = p.measureText(main, 0, caret);
                off = Math.max(0, Math.min(caretX - avail*0.55f, tw - avail));
            }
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
            String s = calc.text();
            fit(p, s, avail, dp(13), dp(8));
            p.setColor(th.dim);
            c.drawText(s, padR, box.top + dp(22), p);
            p.setTypeface(tfReg); p.setTextSize(dp(11));
            c.drawText("долгое нажатие — меню", padR, y2, p);
        } else if (calc.prevLine != null) {
            p.setTypeface(tfMono);
            fit(p, calc.prevLine, avail, dp(20), dp(11));
            p.setColor(th.op); c.drawText(calc.prevLine, padR, y2, p);
        } else {
            p.setTypeface(tfReg); p.setTextSize(dp(12));
            p.setColor(th.dim); c.drawText("введите выражение", padR, y2, p);
        }
    }
    @Override protected void onDetachedFromWindow() { removeCallbacks(longPress); super.onDetachedFromWindow(); }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("c.a.Display");
        String t = (calc.evaluated && calc.result != null) ? calc.result : calc.text();
        if (calc.err != null) t = t + " | " + calc.err;
        info.setText(t);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x=e.getX(), y=e.getY();
        int a = e.getActionMasked();
        if (a==MotionEvent.ACTION_DOWN) {
            downX=(int)x; downY=(int)y; downT=System.currentTimeMillis(); moved=false;
            postDelayed(longPress, 480);
        } else if (a==MotionEvent.ACTION_MOVE) {
            if (Math.abs(x-downX)>dp(8) || Math.abs(y-downY)>dp(8)) { moved=true; removeCallbacks(longPress); }
            if (moved) { scrolled = true; off = Math.max(0, off - (x-downX)); downX=(int)x; invalidate(); }
        } else if (a==MotionEvent.ACTION_UP) {
            removeCallbacks(longPress);
            if (!moved && System.currentTimeMillis()-downT < 480) placeCaret(x);
        } else removeCallbacks(longPress);
        return true;
    }
    void placeCaret(float x) {
        if (calc.evaluated) return;
        String s = calc.text();
        p.setTypeface(tfMono);
        float avail = box.width()-dp(30);
        fit(p, s, avail, dp(28), dp(15));
        float tw = fitW;
        float start = tw<=avail ? box.right-dp(14)-tw : box.left+dp(16)-off;
        float target = x - dp(6);
        // ширина префикса монотонна — бинарный поиск вместо O(n)
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (start + p.measureText(s, 0, mid) >= target) hi = mid; else lo = mid + 1;
        }
        calc.cur = lo; scrolled = false; feedback(); invalidate();
    }
}

static final class K {
    final String l, a; final int t; String al, aa;
    K(String l,String a,int t){ this.l=l; this.a=a; this.t=t; }
    K alt(String l,String a){ this.al=l; this.aa=a; return this; }
}
// Категория t: 0 цифра · 1 оператор · 2 функция · 3 равно · 4 сброс · 5 память/режим · 6 удаление
static final K[] BASIC = new K[]{
    new K("ƒx","page",5), new K("(","(",2), new K(")",")",2), new K("⌫","del",6), new K("AC","ac",4),
    new K("M+","mplus",5), new K("MR","mr",5), new K("ANS","ans",5), new K("%","%",1), new K("÷","/",1),
    new K("7","7",0), new K("8","8",0), new K("9","9",0), new K("xʸ","^",1), new K("×","*",1),
    new K("4","4",0), new K("5","5",0), new K("6","6",0), new K("√","sqrt(",2), new K("−","-",1),
    new K("1","1",0), new K("2","2",0), new K("3","3",0), new K("π","π",2), new K("+","+",1),
    new K("±","neg",1), new K("0","0",0), new K(".",".",0), new K("e","e",2), new K("=","eq",3)
};
static final K[] SCIK = new K[]{
    new K("123","page",5), new K("(","(",2), new K(")",")",2), new K("⌫","del",6), new K("AC","ac",4),
    new K("2nd","second",5),
    new K("sin","sin(",2).alt("sin⁻¹","asin("),
    new K("cos","cos(",2).alt("cos⁻¹","acos("),
    new K("tan","tan(",2).alt("tan⁻¹","atan("),
    new K("÷","/",1).alt("mod"," mod "),
    new K("ln","ln(",2).alt("log₂","log2("),
    new K("log","log(",2).alt("10ˣ","pow10("),
    new K("eˣ","exp(",2).alt("×10ˣ","eexp"),
    new K("x²","sq",2).alt("x³","cube"),
    new K("×","*",1),
    new K("1/x","inv",2), new K("∛","cbrt(",2), new K("n!","!",2), new K("|x|","abs(",2), new K("−","-",1),
    new K("⌊x⌋","floor(",2).alt("⌈x⌉","ceil("), new K("rnd","round(",2), new K("π","π",2), new K("τ","τ",2), new K("+","+",1),
    new K("MC","mc",5), new K("M+","mplus",5), new K("MR","mr",5), new K("ANS","ans",5), new K("=","eq",3)
};
// Научный блок ландшафта: 3 колонки × 6 рядов, ни одного дубля с BASIC.
static final K[] LSCI = new K[]{
    new K("2nd","second",5),
    new K("sin","sin(",2).alt("sin⁻¹","asin("),
    new K("cos","cos(",2).alt("cos⁻¹","acos("),
    new K("tan","tan(",2).alt("tan⁻¹","atan("),
    new K("ln","ln(",2).alt("log₂","log2("),
    new K("log","log(",2).alt("10ˣ","pow10("),
    new K("eˣ","exp(",2),
    new K("x²","sq",2).alt("x³","cube"),
    new K("1/x","inv",2),
    new K("∛","cbrt(",2), new K("n!","!",2), new K("|x|","abs(",2),
    new K("mod"," mod ",1),
    new K("⌊x⌋","floor(",2),
    new K("rnd","round(",2),
    new K("τ","τ",2), new K("MC","mc",5), new K("×10ˣ","eexp",2)
};
// ячейка бывшего ƒx в ландшафте: ⌈x⌉ больше нигде не встречается
static final K LAND_EXTRA = new K("⌈x⌉","ceil(",2);

final class Keys extends View {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Rect nb = new Rect();
    RectF[] rects; LinearGradient[] grads;
    int pressed = -1; boolean landscape;
    final int[] loc = new int[2];
    AccessibilityNodeProvider acc;
    final Runnable rep = new Runnable(){ public void run(){ if (pressed>=0) { calc.del(); refreshDisplay(); postDelayed(this, 55); } } };
    Keys(Context c){ super(c); setContentDescription("Клавиши калькулятора"); }
    int cols(){ return landscape ? 8 : 5; }
    K key(int i) {
        if (landscape) {
            int row=i/8, col=i%8;
            if (col < 3) return LSCI[row*3+col];
            K k = BASIC[row*5 + (col-3)];
            return k.a.equals("page") ? LAND_EXTRA : k;
        }
        return sci ? SCIK[i] : BASIC[i];
    }
    String labelOf(K k){ return (second && k.al != null) ? k.al : k.l; }
    String actionOf(K k){ return (second && k.aa != null) ? k.aa : k.a; }
    void layoutKeys() {
        int w=getWidth(), h=getHeight(), C=cols(), n=C*6;
        if (rects == null || rects.length != n) {
            rects = new RectF[n]; grads = new LinearGradient[n];
            for (int i=0;i<n;i++) rects[i] = new RectF();
        }
        float g = dp(5), cw = (w - g*(C+1))/C, ch = (h - g*7)/6f;
        for (int i=0;i<n;i++) {
            int row=i/C, col=i%C;
            float l = g + col*(cw+g), t = g + row*(ch+g);
            rects[i].set(l, t, l+cw, t+ch);
            grads[i] = null;                    // координаты изменились
        }
    }
    RectF rect(int i) {
		if (rects == null) layoutKeys();
		return (i>=0 && i<rects.length) ? rects[i] : null;
	}
	void invalidateKey(int i) {
		RectF q = rect(i);
		if (q == null) return;
		invalidate((int)Math.floor(q.left)-1, (int)Math.floor(q.top)-1,
				(int)Math.ceil(q.right)+1, (int)Math.ceil(q.bottom)+1);
	}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
		landscape = w > h*1.25f;
		removeCallbacks(rep);
		pressed = -1;
		layoutKeys();
		if (opt != null) opt.invalidate();
	}
    @Override protected void onDetachedFromWindow(){ removeCallbacks(rep); pressed=-1; super.onDetachedFromWindow(); }
    @Override protected void onDraw(Canvas c) {
        if (rects == null) layoutKeys();
        int n = rects.length;
        float pad = dp(3), rad = dp(14), inset = dp(0.6f);
        float hotStroke = dp(2), stroke = dp(1.2f), secStroke = dp(2.4f);
        float textPad = dp(6), tsMin = dp(9), hintTs = dp(10), hintDy = dp(4), hintY = dp(14);
        p.setTextAlign(Paint.Align.CENTER);
        for (int i=0;i<n;i++) {
            RectF q = rects[i];
            if (c.quickReject(q)) continue;
            p.setColor(th.bg);
            c.drawRect(q.left-pad, q.top-pad, q.right+pad, q.bottom+pad, p);
            K k = key(i);
            boolean alt = second && k.al != null;
            String label = labelOf(k);
            boolean hot = i == pressed;
            int hue, fill;
            switch (k.t) {
                case 1:  hue=th.op;     fill=hot?th.kOpHot:th.kOp;     break;
                case 2:  hue=th.fn;     fill=hot?th.kFnHot:th.kFn;     break;
                case 4:  hue=th.danger; fill=hot?th.kDelHot:th.kDel;   break;
                case 6:  hue=th.warn;   fill=hot?th.kWarnHot:th.kWarn; break;
                case 5:  hue=th.mem;    fill=hot?th.kMemHot:th.kMem;   break;
                default: hue=th.text;   fill=hot?th.kDigitHot:th.key;  break;
            }
            if (k.t == 3) {
                p.setColor((th.accent & 0x00FFFFFF) | 0x26000000);
                c.drawRoundRect(q.left-pad, q.top-pad, q.right+pad, q.bottom+pad, rad+pad, rad+pad, p);
                LinearGradient g = grads[i];
                if (g == null) {
                    g = new LinearGradient(q.left, q.top, q.right, q.bottom, th.accent, th.accent2, Shader.TileMode.CLAMP);
                    grads[i] = g;
                }
                p.setShader(g);
                c.drawRoundRect(q, rad, rad, p);
                p.setShader(null);
                if (hot) { p.setColor(0x55FFFFFF); c.drawRoundRect(q, rad, rad, p); }
                hue = 0xFF0A0D13;
            } else {
                p.setColor(fill);
                c.drawRoundRect(q, rad, rad, p);
                if (k.t != 0) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(hot ? hotStroke : stroke);
                    p.setColor((hue & 0x00FFFFFF) | (hot ? 0xB0000000 : 0x5C000000));
                    c.drawRoundRect(q.left+inset, q.top+inset, q.right-inset, q.bottom-inset, rad, rad, p);
                    p.setStyle(Paint.Style.FILL);
                }
                if (k.a.equals("second") && second) {
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(secStroke); p.setColor(th.accent);
                    c.drawRoundRect(q, rad, rad, p); p.setStyle(Paint.Style.FILL);
                }
            }
            p.setColor(hue);
            p.setTypeface(k.t==0 || k.t==3 || k.t==1 ? tfBold : tfReg);
            float want = dp(k.t==0 ? 40 : k.t==3 ? 46 : k.t==1 ? 32 : k.t==4 ? 27 : 24);
            float ts = fit(p, label, q.width()-textPad, Math.min(q.height()*0.58f, want), tsMin);
            c.drawText(label, q.centerX(), q.centerY() + ts*0.36f + (k.al!=null ? hintDy : 0), p);
            if (k.al != null) {
                p.setTypeface(tfReg);
                p.setTextSize(hintTs);
                p.setColor((hue & 0x00FFFFFF) | 0x99000000);
                c.drawText(alt ? k.l : k.al, q.centerX(), q.top + hintY, p);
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
        int a = e.getActionMasked();
        if (a==MotionEvent.ACTION_DOWN) {
            int old = pressed;
            pressed = hit(x,y);
            if (pressed>=0) {
                String act = actionOf(key(pressed));
                act(act);
                if (act.equals("del")) postDelayed(rep, 380);
            }
            invalidateKey(old); invalidateKey(pressed);
        } else if (a==MotionEvent.ACTION_MOVE) {
            // палец ушёл с клавиши — подсветка и автоповтор отменяются
            RectF q = rect(pressed);
            if (pressed>=0 && (q == null || !q.contains(x,y))) {
                removeCallbacks(rep);
                int old = pressed; pressed = -1;
                invalidateKey(old);
            }
        } else if (a==MotionEvent.ACTION_UP || a==MotionEvent.ACTION_CANCEL) {
            removeCallbacks(rep);
            int old = pressed; pressed = -1;
            invalidateKey(old);
        }
        return true;
    }
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("c.a.Keys");
        info.setText(landscape ? "Обе панели" : (sci ? "Научная панель" : "Основная панель"));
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
                info.setContentDescription(spoken(actionOf(k), labelOf(k)));
                info.setClickable(true); info.setEnabled(true); info.setVisibleToUser(true);
                nb.set((int)q.left,(int)q.top,(int)q.right,(int)q.bottom);
                info.setBoundsInParent(nb);
                nb.offset(loc[0], loc[1]);
                info.setBoundsInScreen(nb);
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
    // один слушатель на все строки: запись приезжает через tag
    final View.OnClickListener delClick = new View.OnClickListener(){
        public void onClick(View v) {
            Rec rec = (Rec) v.getTag();
            if (rec == null) return;
            feedback();
            undoHist = new ArrayList<Rec>(hist); undoExpr = null;
            hist.remove(rec); histChanged(); histSync(); refresh(); saveSoon();
            toast("Запись удалена — можно отменить");
        }
    };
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
            del.setOnClickListener(delClick);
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
        if (rec.time == null) {
            if (timeFmt == null) timeFmt = DateFormat.getTimeFormat(A.this);
            stamp.setTime(rec.t);
            rec.time = timeFmt.format(stamp);
        }
        if (rec.rLine == null) rec.rLine = "= " + rec.r;
        e.setText(rec.e);
        r.setText(rec.rLine);
        t.setText(rec.time);
        del.setTag(rec);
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
    close.setId(1);
    close.setOnClickListener(click);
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
            calc.ins(val); warnOverflow();
            toggleHistory();
        }
    });
    list.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener(){
        public boolean onItemLongClick(android.widget.AdapterView<?> a, View v, int i, long id){
            showMenu(v, (Rec) adapter.getItem(i));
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
    undoBtn.setId(2);
    undoBtn.setOnClickListener(click);
    TextView clear = new TextView(this);
    clear.setText("ОЧИСТИТЬ"); clear.setTextSize(12); clear.setTextColor(th.danger);
    clear.setPadding(dp(14), dp(6), dp(6), dp(6));
    clear.setId(3);
    clear.setOnClickListener(click);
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
    if (code==KeyEvent.KEYCODE_MOVE_HOME) { calc.cur=0; disp.invalidate(); return true; }
    if (code==KeyEvent.KEYCODE_MOVE_END) { calc.cur=calc.ex.length(); disp.invalidate(); return true; }
    return super.onKeyDown(code, e);
}
}
