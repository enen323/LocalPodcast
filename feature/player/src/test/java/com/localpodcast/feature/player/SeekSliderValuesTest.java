package com.localpodcast.feature.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import android.content.Context;
import android.graphics.Canvas;
import android.view.ContextThemeWrapper;

import androidx.test.core.app.ApplicationProvider;

import com.google.android.material.slider.Slider;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/**
 * 进度滑块取值回归测试。
 *
 * <p>崩溃现场：播放器页把带小数的时长秒数直接设为滑块 valueTo，而滑块声明
 * {@code stepSize=1}，Material Slider 在绘制时校验步长并抛出
 * {@code IllegalStateException}，导致“本地播客 keeps stopping”。
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SeekSliderValuesTest {

    /** 与 fragment_player.xml 中滑块配置一致：valueFrom=0、valueTo=100、stepSize=1。 */
    private static Slider configuredSlider() {
        Context themed = new ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(),
                com.google.android.material.R.style.Theme_MaterialComponents);
        Slider slider = new Slider(themed);
        slider.setValueFrom(0f);
        slider.setValueTo(100f);
        slider.setStepSize(1f);
        slider.measure(0, 0);
        slider.layout(0, 0, 1000, 100);
        return slider;
    }

    /** 触发绘制时的配置校验，正是崩溃堆栈中 onDraw → validateConfigurationIfDirty 的路径。 */
    private static void forceDraw(Slider slider) {
        slider.draw(new Canvas());
    }

    @Test
    public void rawFractionalValueToReproducesCrash() {
        // 崩溃日志中的两个时长：本地文件 5475.918s、在线流 6067.513s。
        Slider slider = configuredSlider();
        slider.setValueTo(5475918L / 1000f);
        assertThrows(IllegalStateException.class, () -> forceDraw(slider));

        Slider online = configuredSlider();
        online.setValueTo(6067513L / 1000f);
        assertThrows(IllegalStateException.class, () -> forceDraw(online));
    }

    @Test
    public void fixedValuesKeepSliderValidForObservedDurations() {
        long[] durations = {0L, 1000L, 5475918L, 6067513L};
        for (long duration : durations) {
            Slider slider = configuredSlider();
            slider.setValueTo(SeekSliderValues.valueTo(duration));
            slider.setValue(SeekSliderValues.value(duration / 2L, duration));
            forceDraw(slider);
            assertEquals(0f, SeekSliderValues.valueTo(duration) % 1f, 0f);
        }
        assertEquals(5476f, SeekSliderValues.valueTo(5475918L), 0f);
        assertEquals(6068f, SeekSliderValues.valueTo(6067513L), 0f);
    }

    @Test
    public void positionIsClampedToDuration() {
        assertEquals(5476f, SeekSliderValues.value(9_000_000L, 5_475_918L), 0f);
        assertEquals(0f, SeekSliderValues.value(-1000L, 5_475_918L), 0f);
        assertEquals(1f, SeekSliderValues.valueTo(0L), 0f);
    }
}
