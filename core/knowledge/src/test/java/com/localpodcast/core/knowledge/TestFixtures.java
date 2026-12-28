package com.localpodcast.core.knowledge;

import com.localpodcast.core.model.knowledge.TranscriptSegment;

import java.util.Arrays;
import java.util.List;

/** 知识能力单元测试用的转写样例。 */
final class TestFixtures {

    static final String SRT = "1\n"
            + "00:00:10,000 --> 00:00:18,000\n"
            + "欢迎收听本期节目，我是主持人李明，今天邀请到嘉宾王芳教授聊远程办公。\n\n"
            + "2\n"
            + "00:00:20,000 --> 00:00:30,000\n"
            + "王芳教授认为远程办公的关键不是工具，而是团队信任与异步沟通，大家要减少不必要的会议。\n\n"
            + "3\n"
            + "00:01:30,000 --> 00:01:42,000\n"
            + "说到阅读，《深度工作》和《远程办公指南》这两本书对我影响很大，详见 https://example.com/remote-guide\n\n"
            + "4\n"
            + "00:02:40,000 --> 00:02:52,000\n"
            + "关于团队协作，我还推荐《高效能人士的七个习惯》，资料在 https://example.com/team\n";

    private TestFixtures() {
    }

    static List<TranscriptSegment> segments() {
        return Arrays.asList(
                new TranscriptSegment(10_000L, 18_000L,
                        "欢迎收听本期节目，我是主持人李明，今天邀请到嘉宾王芳教授聊远程办公。"),
                new TranscriptSegment(20_000L, 30_000L,
                        "王芳教授认为远程办公的关键不是工具，而是团队信任与异步沟通，大家要减少不必要的会议。"),
                new TranscriptSegment(90_000L, 102_000L,
                        "说到阅读，《深度工作》和《远程办公指南》这两本书对我影响很大，详见 https://example.com/remote-guide"),
                new TranscriptSegment(160_000L, 172_000L,
                        "关于团队协作，我还推荐《高效能人士的七个习惯》，资料在 https://example.com/team"));
    }
}
