package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.model.ToolStatus;
import java.util.List;
import java.util.Map;

/**
 * Server-side SVG charts, so the pages need no JavaScript. Labels are escaped, and colours are set with
 * attributes (not style="..."), which the Content-Security-Policy allows.
 */
public final class Charts {
    public static final Map<ToolStatus, String> COLOURS = Map.of(
        ToolStatus.AVAILABLE, "#17703f", ToolStatus.ON_JOB, "#1d5fa8",
        ToolStatus.IN_MAINTENANCE, "#c77700", ToolStatus.IN_TRANSIT, "#6b4fbb");

    private Charts() { }

    static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /** One horizontal bar per base, split into coloured segments by tool status. */
    @SuppressWarnings("unchecked")
    public static String toolsByBase(List<Map<String, Object>> perBase) {
        int labelW = 150, barW = 330, rowH = 34, top = 6;
        int max = 1;
        for (Map<String, Object> row : perBase) {
            int total = ((Map<String, Integer>) row.get("counts")).values().stream().mapToInt(Integer::intValue).sum();
            max = Math.max(max, total);
        }
        int h = top + perBase.size() * rowH + 4;
        StringBuilder svg = new StringBuilder();
        svg.append("<svg class=\"chart\" viewBox=\"0 0 540 ").append(h).append("\" role=\"img\" aria-label=\"Tools per base by status\">");
        int y = top;
        for (Map<String, Object> row : perBase) {
            Map<String, Integer> counts = (Map<String, Integer>) row.get("counts");
            int total = counts.values().stream().mapToInt(Integer::intValue).sum();
            svg.append("<text x=\"").append(labelW - 10).append("\" y=\"").append(y + 17)
               .append("\" text-anchor=\"end\" class=\"axis\">").append(esc((String) row.get("base"))).append("</text>");
            svg.append("<rect x=\"").append(labelW).append("\" y=\"").append(y + 4).append("\" width=\"").append(barW)
               .append("\" height=\"20\" rx=\"4\" fill=\"#eef1f6\"/>");
            double x = labelW;
            for (ToolStatus s : ToolStatus.values()) {
                int n = counts.getOrDefault(s.name(), 0);
                if (n == 0) continue;
                double w = barW * n / (double) max;
                svg.append("<rect x=\"").append(fmt(x)).append("\" y=\"").append(y + 4).append("\" width=\"").append(fmt(w - 2))
                   .append("\" height=\"20\" rx=\"3\" fill=\"").append(COLOURS.get(s)).append("\"><title>")
                   .append(esc(row.get("base") + ": " + n + " " + s.getLabel().toLowerCase())).append("</title></rect>");
                if (w > 18) {
                    svg.append("<text x=\"").append(fmt(x + w / 2 - 1)).append("\" y=\"").append(y + 18)
                       .append("\" text-anchor=\"middle\" class=\"seg\">").append(n).append("</text>");
                }
                x += w;
            }
            svg.append("<text x=\"").append(labelW + barW + 10).append("\" y=\"").append(y + 18).append("\" class=\"total\">")
               .append(total).append(" tools</text>");
            y += rowH;
        }
        return svg.append("</svg>").toString();
    }

    /** Vertical columns, for example work orders completed per month. */
    public static String columns(Map<String, Integer> values) {
        int w = 540, h = 200, left = 10, bottom = 30, top = 20;
        int max = Math.max(1, values.values().stream().mapToInt(Integer::intValue).max().orElse(1));
        int n = Math.max(1, values.size());
        double slot = (w - left * 2) / (double) n;
        double colW = Math.min(46, slot * 0.55);
        StringBuilder svg = new StringBuilder("<svg class=\"chart\" viewBox=\"0 0 " + w + " " + h + "\" role=\"img\" aria-label=\"Completed work orders per month\">");
        svg.append("<line x1=\"").append(left).append("\" y1=\"").append(h - bottom).append("\" x2=\"").append(w - left)
           .append("\" y2=\"").append(h - bottom).append("\" stroke=\"#dde3ec\"/>");
        int i = 0;
        for (Map.Entry<String, Integer> e : values.entrySet()) {
            double cx = left + slot * i + slot / 2;
            double colH = (h - bottom - top) * e.getValue() / (double) max;
            double y = h - bottom - colH;
            boolean last = i == n - 1;
            svg.append("<rect x=\"").append(fmt(cx - colW / 2)).append("\" y=\"").append(fmt(y)).append("\" width=\"").append(fmt(colW))
               .append("\" height=\"").append(fmt(Math.max(colH, 1))).append("\" rx=\"4\" fill=\"").append(last ? "#1d5fa8" : "#9fbbe0")
               .append("\"><title>").append(esc(e.getKey() + ": " + e.getValue() + " completed")).append("</title></rect>");
            svg.append("<text x=\"").append(fmt(cx)).append("\" y=\"").append(fmt(y - 6)).append("\" text-anchor=\"middle\" class=\"val\">")
               .append(e.getValue()).append("</text>");
            svg.append("<text x=\"").append(fmt(cx)).append("\" y=\"").append(h - 10).append("\" text-anchor=\"middle\" class=\"axis\">")
               .append(esc(e.getKey().substring(0, 3))).append("</text>");
            i++;
        }
        return svg.append("</svg>").toString();
    }

    /** A ring showing a percentage, for example fleet readiness 58%. */
    public static String ring(long percent, String colour) {
        double r = 42, c = 2 * Math.PI * r;
        double on = c * Math.max(0, Math.min(100, percent)) / 100.0;
        return "<svg class=\"ring\" viewBox=\"0 0 100 100\" role=\"img\" aria-label=\"" + percent + " percent\">"
            + "<circle cx=\"50\" cy=\"50\" r=\"42\" fill=\"none\" stroke=\"#e6ebf2\" stroke-width=\"10\"/>"
            + "<circle cx=\"50\" cy=\"50\" r=\"42\" fill=\"none\" stroke=\"" + colour + "\" stroke-width=\"10\" stroke-linecap=\"round\""
            + " stroke-dasharray=\"" + fmt(on) + " " + fmt(c) + "\" transform=\"rotate(-90 50 50)\"/>"
            + "<text x=\"50\" y=\"56\" text-anchor=\"middle\" class=\"ring-num\">" + percent + "%</text></svg>";
    }

    private static String fmt(double d) {
        return String.format(java.util.Locale.ROOT, "%.1f", d);
    }
}
