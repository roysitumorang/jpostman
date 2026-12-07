package id.sadia.jpostman.util;

import id.sadia.jpostman.model.KeyValue;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UrlUtilTest {
    @Test
    void parsesQueryAsTyped() {
        List<KeyValue> rows = UrlUtil.parseQuery("https://x.io/a?b=1&c&d={{v}}#frag");
        assertEquals(3, rows.size());
        assertEquals("b", rows.get(0).key);
        assertEquals("1", rows.get(0).value);
        assertEquals("c", rows.get(1).key);
        assertEquals("{{v}}", rows.get(2).value);
    }

    @Test
    void rebuildsQuerySkippingDisabledRows() {
        KeyValue off = new KeyValue("off", "1");
        off.enabled = false;
        String url = UrlUtil.withQuery("https://x.io/a?old=1", List.of(new KeyValue("a", "1"), off, new KeyValue("b", "")));
        assertEquals("https://x.io/a?a=1&b", url);
    }

    @Test
    void toUriAddsSchemeAndEscapes() {
        assertEquals("http://x.io/a%20b?q=%C3%A9&r=%41", UrlUtil.toUri("x.io/a b?q=é&r=%41").toString());
    }
}
