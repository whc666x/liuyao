import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/** 起卦算法自检（不打包进 jar）。 */
public class CastProbe {
    public static void main(String[] args) throws Exception {
        LocalDateTime t = LocalDateTime.of(2026, 12, 11, 16, 59);
        System.out.println("时间起卦值 = " + Arrays.toString(LiuYaoApp.timeCast(t)));
        System.out.println("数字起卦 3,8   = " + Arrays.toString(LiuYaoApp.numberCast(3, 8, 5)));
        System.out.println("数字起卦 8,8   = " + Arrays.toString(LiuYaoApp.numberCast(8, 8, 0)));
        System.out.println("数字起卦 9,17  = " + Arrays.toString(LiuYaoApp.numberCast(9, 17, 7)));

        LiuYaoCore.Chart chart = LiuYaoCore.chart(t, LiuYaoApp.timeCast(t));
        System.out.println();
        System.out.println(chart.summaryText());
        System.out.println("变卦名 = " + chart.bian.name + " 动爻=" + chart.movingText());

        // 六合 / 六害 / 三合 / 刑 基本自检
        check("子丑六合", LiuYaoAux.liuHe(0, 1));
        check("午未六合", LiuYaoAux.liuHe(6, 7));
        check("子午非六合", !LiuYaoAux.liuHe(0, 6));
        check("子午相冲", LiuYaoAux.liuChong(0, 6));
        check("子未相害", LiuYaoAux.liuHai(0, 7));
        check("丑午相害", LiuYaoAux.liuHai(1, 6));
        check("子午非相害", !LiuYaoAux.liuHai(0, 6));
        check("申子半合", LiuYaoAux.sanHe(8, 0));
        check("寅午半合", LiuYaoAux.sanHe(2, 6));
        check("寅申相刑", !LiuYaoAux.xingLabel(2, 8).isEmpty());
        check("子卯相刑", !LiuYaoAux.xingLabel(0, 3).isEmpty());
        check("辰辰自刑", LiuYaoAux.xingLabel(4, 4).equals("自刑"));

        // 旺衰
        check("月木爻木=旺", LiuYaoAux.wangShuai(0, 0).equals("旺"));
        check("月木爻火=相", LiuYaoAux.wangShuai(0, 1).equals("相"));
        check("月木爻水=休", LiuYaoAux.wangShuai(0, 4).equals("休"));
        check("月木爻金=囚", LiuYaoAux.wangShuai(0, 3).equals("囚"));
        check("月木爻土=死", LiuYaoAux.wangShuai(0, 2).equals("死"));

        // 用神体系：乾宫(金) 用神妻财=木，原神子孙=水，忌神兄弟=金，仇神父母=土
        check("乾宫妻财为木", LiuYaoAux.elemOfRelation(3, 3) == 0);
        check("乾宫子孙为水", LiuYaoAux.elemOfRelation(3, 2) == 4);
        check("乾宫父母为土", LiuYaoAux.elemOfRelation(3, 0) == 2);
        check("乾宫官鬼为火", LiuYaoAux.elemOfRelation(3, 4) == 1);

        // 神煞：日支寅(寅午戌) → 驿马申 桃花卯 华盖戌 将星午 劫煞亥
        List<String> s = LiuYaoAux.shenSha(0, 2, 8);
        check("寅日驿马在申", s.contains("驿马"));
        check("寅日桃花在卯", LiuYaoAux.shenSha(0, 2, 3).contains("桃花"));
        check("寅日华盖在戌", LiuYaoAux.shenSha(0, 2, 10).contains("华盖"));
        check("寅日将星在午", LiuYaoAux.shenSha(0, 2, 6).contains("将星"));
        check("寅日劫煞在亥", LiuYaoAux.shenSha(0, 2, 11).contains("劫煞"));
        check("甲日贵人在丑", LiuYaoAux.shenSha(0, 2, 1).contains("贵人"));
        check("甲日文昌在巳", LiuYaoAux.shenSha(0, 2, 5).contains("文昌"));
        check("甲日羊刃在卯", LiuYaoAux.shenSha(0, 2, 3).contains("羊刃"));

        // 进神退神
        check("寅化卯进", LiuYaoAux.jinTui(0, 2, 3).equals("化进神"));
        check("卯化寅退", LiuYaoAux.jinTui(0, 3, 2).equals("化退神"));
        check("辰化未进", LiuYaoAux.jinTui(2, 4, 7).equals("化进神"));
        check("丑化辰进", LiuYaoAux.jinTui(2, 1, 4).equals("化进神"));
        check("辰化丑退", LiuYaoAux.jinTui(2, 4, 1).equals("化退神"));

        // 历史记录批量导出文本
        List<LiuYaoHistory.Entry> list = LiuYaoHistory.load();
        System.out.println("历史条数 = " + list.size());
        System.out.println(LiuYaoText.markdownAll(list));
        System.out.println("PROBE DONE");
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "[OK]   " : "[FAIL] ") + name);
    }
}
