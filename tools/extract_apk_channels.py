#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
从 IPTV.V4.1.8Z-92.apk 的 assets 中提取直播源，生成 app/src/main/res/raw/live（M3U）。

背景
----
原 APK 的鉴权（/EPG/interEpg/user/default/authorize）与升级通道已被证实会下发恶意
代码，因此本项目不复用 APK 的任何联网行为，只把 assets 里静态的频道地址搬过来。

数据来源（均为 APK 内的静态资源，不联网）：
  assets/channelData.json  频道列表，216 条记录 / 106 个唯一 channelNo
                           （同一频道会在 ALL 与其所属分类下重复出现）
  assets/channelType.json  分类编码到中文名的映射

只取 uAddress（单播 HTTP 直播地址）和 ruAddress（回看地址前缀，以 playseek= 结尾，
输出成 M3U 的 catchup-source）。其余地址字段有意丢弃：
  mAddress  rtp:// 组播，ExoPlayer 无法直接播放，留着只会拖慢换台重试
  tuAddress 时移，需要拼 npt 秒偏移，本项目暂无时移入口
  logo      形如 /img/channelLogo/CHLOGO78.jpg，是被控服务器上的相对路径，不引用

用法：
  python tools/extract_apk_channels.py <apk_assets_dir> [-o <输出文件>]
"""

import argparse
import json
import os
import sys
from collections import OrderedDict

# 分类优先级：一个频道往往同时挂在多个分类下（例如"河南卫视高清"同时属于
# PROVINCOAL / Local / SatelliteTV / ALL），M3U 的 group-title 只能有一个，
# 按下面的顺序取第一个命中的分类。
#
# 注意 Local 与 PROVINCOAL 在本份数据里是完全相同的 17 个频道，所以 Local 实际
# 永远不会被选中，"地方频道"分组不会出现——这是数据本身如此，不是漏提取。
CATEGORY_PRIORITY = ["CCTV", "SatelliteTV", "PROVINCOAL", "Local", "JPPD", "SHFW", "ALL"]

# 分组在 M3U 里的输出顺序（未列出的分类追加在最后）
GROUP_ORDER = ["CCTV", "SatelliteTV", "PROVINCOAL", "Local", "JPPD", "SHFW", "ALL"]

# channelType.json 里 ALL 的名字是"全部频道"，但在这里它的语义是"没有更具体的
# 分类"，改叫"其他频道"更贴切
GROUP_NAME_OVERRIDE = {"ALL": "其他频道"}


def load_json(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def build(assets_dir):
    channels = load_json(os.path.join(assets_dir, "channelData.json"))
    types = load_json(os.path.join(assets_dir, "channelType.json"))

    group_names = {t["code"]: t["name"] for t in types}
    group_names.update(GROUP_NAME_OVERRIDE)

    # 按 channelNo 去重，同时汇总该频道出现过的所有分类
    merged = OrderedDict()
    for ch in channels:
        no = ch["channelNo"]
        if no not in merged:
            merged[no] = {
                "channelNo": no,
                "name": ch["name"],
                "url": ch["uAddress"],
                "catchup": ch.get("ruAddress") or "",
                "sort": ch.get("sort") or 0,
                "categories": set(),
            }
        elif merged[no]["url"] != ch["uAddress"]:
            print(
                "警告: channelNo %s 出现了不同的 uAddress，保留先出现的那个" % no,
                file=sys.stderr,
            )
        merged[no]["categories"].add(ch["categoryCode"])

    for item in merged.values():
        item["group"] = next(
            (c for c in CATEGORY_PRIORITY if c in item["categories"]),
            "ALL",
        )

    def group_rank(code):
        return GROUP_ORDER.index(code) if code in GROUP_ORDER else len(GROUP_ORDER)

    ordered = sorted(
        merged.values(),
        key=lambda i: (group_rank(i["group"]), int(i["sort"]), int(i["channelNo"])),
    )
    return ordered, group_names


def render(items, group_names):
    lines = ["#EXTM3U", ""]
    for item in items:
        group = group_names.get(item["group"], item["group"])
        attrs = [
            'tvg-name="%s"' % item["name"],
            'tvg-chno="%s"' % item["channelNo"],
            'group-title="%s"' % group,
        ]
        if item["catchup"]:
            attrs.append('catchup="append"')
            attrs.append('catchup-source="%s"' % item["catchup"])
        lines.append("#EXTINF:-1 %s,%s" % (" ".join(attrs), item["name"]))
        lines.append(item["url"])
        lines.append("")
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("assets_dir", help="解包后 APK 的 assets 目录")
    parser.add_argument(
        "-o",
        "--output",
        default=os.path.join(
            os.path.dirname(os.path.abspath(__file__)),
            "..",
            "app",
            "src",
            "main",
            "res",
            "raw",
            "live",
        ),
        help="输出的 M3U 文件（默认写入 app/src/main/res/raw/live）",
    )
    args = parser.parse_args()

    items, group_names = build(args.assets_dir)
    output = os.path.normpath(args.output)
    with open(output, "w", encoding="utf-8", newline="\n") as f:
        f.write(render(items, group_names))

    counts = OrderedDict()
    for item in items:
        name = group_names.get(item["group"], item["group"])
        counts[name] = counts.get(name, 0) + 1

    print("已写入 %s" % output)
    print("直播源 %d 条，去重后频道名 %d 个" % (len(items), len({i["name"] for i in items})))
    for name, count in counts.items():
        print("  %-6s %d" % (name, count))


if __name__ == "__main__":
    main()
