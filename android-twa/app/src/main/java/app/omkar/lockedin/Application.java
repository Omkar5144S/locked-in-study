/*
 * Copyright 2020 Google Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package app.omkar.lockedin;

import app.omkar.lockedin.data.StorageMigrator;
import app.omkar.lockedin.di.AppContainer;

public class Application extends android.app.Application {

  private volatile AppContainer container;

  @Override
  public void onCreate() {
      super.onCreate();
      // Install App Check provider immediately at app startup before Firebase Auth/Firestore/Functions calls.
      AppCheckInitializer.install(this, BuildConfig.DEBUG);
      // v3.5.44 G2: Explicitly disable Firestore persistent disk cache so Room is sole offline source of truth.
      app.omkar.lockedin.nativeui.data.FirestoreSyncManager.INSTANCE.ensureMemoryCacheConfigured();
      // CrashLogger, Crashlytics, StorageMigrator, and ColdStartCache are now initialized
      // via androidx.startup Initializers with explicit ordering (Milestone L5).
      app.omkar.lockedin.nativeui.data.OfflineStateManager.INSTANCE.start(this);
      // M-08: Preload BYOK EncryptedSharedPreferences off the main thread.
      app.omkar.lockedin.nativeui.ai.ByokVault.INSTANCE.preloadAsync(this);
      // N14: Defer ColdStartCache prefetch until after the first frame is actually scheduled.
      android.view.Choreographer.getInstance().postFrameCallback(
          frameTimeNanos -> app.omkar.lockedin.nativeui.data.ColdStartCache.INSTANCE.prefetchPostFirstFrame(this)
      );
  }

  @Override
  public void onTrimMemory(int level) {
      super.onTrimMemory(level);
      // v3.5.40 G4: Unload any active local Sensei model immediately under memory pressure.
      app.omkar.lockedin.nativeui.ai.local.LocalAiSessionRegistry.INSTANCE.onTrimMemory(level);
  }

  public AppContainer getContainer() {
      AppContainer current = container;
      if (current == null) {
          synchronized (this) {
              current = container;
              if (current == null) {
                  current = new AppContainer(this);
                  container = current;
              }
          }
      }
      return current;
  }
}
