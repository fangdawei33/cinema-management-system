package cn.edu.cinema.ui;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.time.Duration;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.*;

record Movie(
    String title,
    String english,
    String genre,
    String teaser,
    String plot,
    int image,
    Color tint,
    Color ink) {
  private static final Map<String, Movie> FEATURES =
      Map.ofEntries(
          Map.entry(
              "星海远航",
              new Movie(
                  "星海远航",
                  "BEYOND THE STARS",
                  "科幻 · 冒险",
                  "越过群星，寻找回家的信号。",
                  "一次深空任务中，失联的宇航员在陌生星球收到一段来自地球的儿时录音。氧气耗尽前，他必须找到信号的源头。",
                  0,
                  new Color(0x2c2c55),
                  new Color(0xd1c7ff))),
          Map.entry(
              "山城来信",
              new Movie(
                  "山城来信",
                  "LETTERS FROM THE HILLS",
                  "剧情 · 悬疑",
                  "一封迟到的信，一座雨中的城。",
                  "母亲留下的旧信里，写着一处早已消失的门牌。沿着跨江索道和石阶，林遥在雨季的山城里重新拼起一段往事。",
                  1,
                  new Color(0x103e46),
                  new Color(0x8aead5))),
          Map.entry(
              "夏日回声",
              new Movie(
                  "夏日回声",
                  "ECHOES OF SUMMER",
                  "青春 · 剧情",
                  "在夏天结束前，再骑一次环海路。",
                  "离开小镇的前一天，两位儿时伙伴带着一台旧录音机，沿海岸线寻找记忆里的声音，也终于说出了没来得及说的告别。",
                  2,
                  new Color(0x553129),
                  new Color(0xffd09b))),
          feature(
              "雪线之上",
              "ABOVE THE SNOWLINE",
              "冒险 · 剧情",
              "风停之前，山顶还有一盏灯。",
              "一支登山队撤离后，气象员周衡独自回到雪线。他要赶在风暴抵达前，重启山口最后一座信标。",
              3,
              0x243c58,
              0xbce5ff),
          feature(
              "雾港夜航",
              "THE LAST FERRY",
              "悬疑 · 剧情",
              "最后一班渡轮，驶向消失的码头。",
              "大雾封港的夜晚，一张旧船票把调查员带回停航多年的渡口。船舱里，乘客都认得他。",
              4,
              0x113741,
              0x9be4e6),
          feature(
              "长安灯影",
              "LANTERNS OF CHANG'AN",
              "古装 · 奇幻",
              "今夜，长安的灯会说话。",
              "上元夜，制灯师发现每一盏灯都藏着一个愿望。她循着灯火，寻找父亲最后的作品。",
              5,
              0x532534,
              0xffce90),
          feature(
              "蓝鲸之歌",
              "SONG OF THE BLUE",
              "自然 · 纪录",
              "循着歌声，潜入深蓝。",
              "海洋录音师追踪一头蓝鲸的迁徙路线，从极地冰下到热带海域，记录它穿越洋流的歌声。",
              6,
              0x063451,
              0x84e3ff),
          feature(
              "弯道追光",
              "APEX",
              "运动 · 剧情",
              "最后一个弯道，决定新的起点。",
              "重返赛道的车手和第一次上场的领航员，要在暴雨来临前跑完家乡的山路。",
              7,
              0x502c22,
              0xffbe84),
          feature(
              "云端小镇",
              "ABOVE THE CLOUDS",
              "动画 · 奇幻",
              "搭上开往天空的邮船。",
              "一名小邮差接到一封没有地址的信，跟随风向，在漂浮的岛屿之间寻找收信人。",
              8,
              0x35345a,
              0xffcfe3),
          feature(
              "大漠驼铃",
              "BELLS IN THE SAND",
              "历史 · 冒险",
              "驼铃响起，故乡就在风里。",
              "古道上的驼队穿过沙暴，向导只剩下一幅残缺的地图和一串熟悉的铃声。",
              9,
              0x503124,
              0xffd191),
          feature(
              "月光奏鸣曲",
              "MOONLIT SONATA",
              "音乐 · 爱情",
              "月光落在最后一个琴键上。",
              "钢琴家在湖边重逢昔日的搭档。两人用一个夜晚，续写十年前未完成的乐章。",
              10,
              0x352a57,
              0xe8cbff),
          feature(
              "萤火森林",
              "FOREST OF LIGHT",
              "动画 · 家庭",
              "一只小狐狸，点亮一整片森林。",
              "小狐狸迷路了。一群萤火虫带它走进森林深处，那里藏着一条只有夜晚才看得见的路。",
              11,
              0x17392e,
              0xb5efb3));

  private static Map.Entry<String, Movie> feature(
      String title,
      String en,
      String genre,
      String teaser,
      String plot,
      int index,
      int tint,
      int ink) {
    return Map.entry(
        title, new Movie(title, en, genre, teaser, plot, index, new Color(tint), new Color(ink)));
  }

  static Movie of(String name) {
    return FEATURES.getOrDefault(
        name, new Movie(name, "", "院线放映", "", "", -1, new Color(0x303950), new Color(0xffbd82)));
  }

  static String duration(Map<String, Object> row) {
    return Duration.between(Ui.time(row.get("startTime")), Ui.time(row.get("endTime"))).toMinutes()
        + " 分钟";
  }

  private static final class Sheet {
    static final BufferedImage IMAGE = read("portrait"), EXTRA = read("catalog");

    private static BufferedImage read(String name) {
      try (var in = Movie.class.getResourceAsStream("/posters/" + name + ".png")) {
        return in == null ? null : ImageIO.read(in);
      } catch (java.io.IOException ex) {
        return null;
      }
    }
  }

  BufferedImage extraArt() {
    if (image < 3 || Sheet.EXTRA == null) return null;
    int w = Sheet.EXTRA.getWidth() / 3, h = Sheet.EXTRA.getHeight() / 3;
    return Sheet.EXTRA.getSubimage((image - 3) % 3 * w + 4, (image - 3) / 3 * h + 5, w - 8, h - 10);
  }

  void poster(Graphics2D g, int x, int y, int width, int height, int arc) {
    Graphics2D p = (Graphics2D) g.create(x, y, width, height);
    p.clip(new RoundRectangle2D.Double(0, 0, width, height, arc, arc));
    BufferedImage sheet = Sheet.IMAGE;
    BufferedImage extra = extraArt();
    if (extra != null) {
      p.setRenderingHint(
          RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      p.drawImage(extra, 0, 0, width, height, null);
    } else if (image < 0 || sheet == null) {
      p.scale(width / 460., height / 600.);
      CinemaArt.landscape(p, Math.floorMod(title.hashCode(), 3));
    } else {
      int sw = sheet.getWidth() / 3, sh = sheet.getHeight();
      double scale = Math.max(width / (double) (sw - 8), height / (double) sh);
      int w = (int) Math.ceil((sw - 8) * scale), h = (int) Math.ceil(sh * scale);
      p.setRenderingHint(
          RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      p.drawImage(
          sheet,
          (width - w) / 2,
          (height - h) / 2,
          (width - w) / 2 + w,
          (height - h) / 2 + h,
          image * sw + 4,
          0,
          (image + 1) * sw - 4,
          sh,
          null);
    }
    p.dispose();
  }

  static Font tracking(int size, float track) {
    return new Font("Segoe UI", Font.BOLD, size)
        .deriveFont(Map.of(java.awt.font.TextAttribute.TRACKING, track));
  }

  static String clip(Graphics2D a, String title, int max) {
    if (a.getFontMetrics().stringWidth(title) <= max) return title;
    while (!title.isEmpty() && a.getFontMetrics().stringWidth(title + "…") > max)
      title = title.substring(0, title.offsetByCodePoints(title.length(), -1));
    return title + "…";
  }

  void panorama(Graphics2D p, int w, int h, double fraction) {
    int x = (int) (w * fraction);
    Graphics2D image = (Graphics2D) p.create(x, 0, w - x, h);
    FilmBanner.backdrop(image, title, w - x, h, title.equals("夏日回声") ? .15 : .47);
    image.dispose();
    p.setPaint(
        new GradientPaint(
            x + 2, 0, tint, x + (w - x) * .42f, 0, new Color(tint.getRGB() & 0xffffff, true)));
    p.fillRect(0, 0, w, h);
    p.setPaint(new GradientPaint(0, 0, new Color(15, 20, 34, 0), 0, h, new Color(15, 20, 34, 114)));
    p.fillRect(0, 0, w, h);
  }
}
