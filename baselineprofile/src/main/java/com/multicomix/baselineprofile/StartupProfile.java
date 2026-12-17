package com.multicomix.baselineprofile;

import androidx.benchmark.macro.junit4.BaselineProfileRule;
import androidx.benchmark.macro.MacrobenchmarkScope;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import kotlin.Unit;
import kotlin.jvm.functions.Function1;

/**
 * 采集 MultiComiX 的启动 baseline profile。
 *
 * 覆盖「回桌面 → 冷启动 → 首屏就绪」这一条路径；macRobenchmark 目标变体为
 * `com.multicomix.benchmark`（见 app-android 的 benchmark buildType）。
 */
@RunWith(AndroidJUnit4.class)
public class StartupProfile {
    @Rule
    public final BaselineProfileRule rule = new BaselineProfileRule();

    @Test
    public void startup() {
        rule.collect("com.multicomix.benchmark", new Function1<MacrobenchmarkScope, Unit>() {
            @Override
            public Unit invoke(MacrobenchmarkScope scope) {
                scope.pressHome();
                scope.startActivityAndWait();
                return Unit.INSTANCE;
            }
        });
    }
}
