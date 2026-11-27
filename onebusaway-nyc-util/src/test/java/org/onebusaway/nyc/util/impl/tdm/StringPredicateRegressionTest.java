/**
 * Copyright (C) 2011 Metropolitan Transportation Authority
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.onebusaway.nyc.util.impl.tdm;

import java.lang.reflect.Field;

import org.apache.logging.log4j.Level;
import org.junit.Test;
import org.onebusaway.container.refresh.RefreshService;
import org.onebusaway.nyc.util.impl.vtw.PullOutApiLibrary;
import org.onebusaway.nyc.util.logging.impl.LoggingServiceImpl;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class StringPredicateRegressionTest {
  private static final String[] BLANK = {null, "", " \t\r\n", "\u2003", "\u3000"};
  private static final String[] TEXT = {"value", "\u00a0", "\u200b", "\u0000"};

  @Test
  public void rejectsBlankConfigurationValues() throws Exception {
    ConfigurationServiceImpl service = new ConfigurationServiceImpl();
    for (String value : BLANK) {
      assertInvalidConfiguration(service, "key", value,
          "Configuration values cannot be null (or 'null' as a string!).");
    }
    assertInvalidConfiguration(service, "key", "null",
        "Configuration values cannot be null (or 'null' as a string!).");
  }

  @Test
  public void rejectsBlankConfigurationKeys() throws Exception {
    ConfigurationServiceImpl service = new ConfigurationServiceImpl();
    for (String key : BLANK) {
      assertInvalidConfiguration(service, key, "value", "Configuration item key cannot be null.");
    }
  }

  @Test
  public void preservesNonblankValuesAndSkipsUnchangedUpdates() throws Exception {
    for (String value : TEXT) {
      ConfigurationServiceImpl service = new ConfigurationServiceImpl();
      TransitDataManagerApiLibrary api = mock(TransitDataManagerApiLibrary.class);
      RefreshService refresh = mock(RefreshService.class);
      service.setTransitDataManagerApiLibrary(api);
      service.setRefreshService(refresh);
      service.setConfigurationValue("component", "key", value);
      service.setConfigurationValue("component", "key", value);
      assertEquals(value, service.getConfigurationValueAsString("key", null));
      verify(api, times(1)).setConfigItem("config", "component", "key", value);
      verify(refresh, times(1)).refresh("key");
    }
  }

  @Test
  public void preservesLoggingValidation() {
    LoggingServiceImpl service = new LoggingServiceImpl();
    TransitDataManagerApiLibrary api = mock(TransitDataManagerApiLibrary.class);
    service.setTransitDataManagerApiLibrary(api);
    for (String value : BLANK) {
      try {
        service.log("component", Level.INFO, value);
        fail("Expected blank message rejection");
      } catch (IllegalArgumentException expected) {
        assertEquals("Message to log cannot be blank", expected.getMessage());
      }
    }
    verifyNoInteractions(api);
    for (String value : TEXT) {
      when(api.log("log", "component", Level.INFO.intLevel(), value)).thenReturn("ok");
      assertEquals("ok", service.log("component", Level.INFO, value));
      verify(api).log("log", "component", Level.INFO.intLevel(), value);
    }
  }

  @Test
  public void preservesHostnameValidation() throws Exception {
    for (String value : BLANK) {
      assertNull(field(new TransitDataManagerApiLibrary(value, null, null), "_restApiLibrary"));
      assertNull(field(new PullOutApiLibrary(value, null, null, null), "_restApiLibrary"));
    }
    for (String value : TEXT) {
      assertNotNull(field(new TransitDataManagerApiLibrary(value, null, null), "_restApiLibrary"));
      assertNotNull(field(new PullOutApiLibrary(value, null, null, null), "_restApiLibrary"));
    }
  }

  @Test
  public void preservesEmptyVersusWhitespacePaths() throws Exception {
    for (String path : new String[] {null, "", " ", "\u2003", "/custom/"}) {
      PullOutApiLibrary api = new PullOutApiLibrary("localhost", null, path, null);
      assertEquals(path == null || path.isEmpty() ? "/yardtrek-cron/" : path, field(api, "_apiEndpointPath"));
    }
  }

  private static Object field(Object target, String name) throws Exception {
    Field field = target.getClass().getDeclaredField(name);
    field.setAccessible(true);
    return field.get(target);
  }

  private static void assertInvalidConfiguration(ConfigurationServiceImpl service,
      String key, String value, String message) throws Exception {
    try {
      service.setConfigurationValue("component", key, value);
      fail("Expected invalid configuration rejection");
    } catch (Exception expected) {
      assertEquals(message, expected.getMessage());
    }
  }
}
