package com.wangnyeon.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class OriginVerifyFilterTest {

    private final OriginVerifyFilter filter = new OriginVerifyFilter("s3cret");

    @Test
    void 비밀_헤더가_맞으면_통과시킨다() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/");
        request.addHeader(OriginVerifyFilter.HEADER, "s3cret");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(chain.getRequest()).isSameAs(request);
    }

    @Test
    void 비밀_헤더가_없거나_다르면_403을_준다() throws Exception {
        for (String header : new String[] {null, "wrong", "s3cret "}) {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/recommendations");
            if (header != null) {
                request.addHeader(OriginVerifyFilter.HEADER, header);
            }
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain chain = new MockFilterChain();

            filter.doFilter(request, response, chain);

            assertThat(response.getStatus()).isEqualTo(403);
            assertThat(chain.getRequest()).isNull();
        }
    }

    @Test
    void 서버_안에서_확인하는_프로브_경로는_헤더_없이_통과시킨다() throws Exception {
        for (String path : new String[] {"/livez", "/readyz"}) {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
            MockFilterChain chain = new MockFilterChain();

            filter.doFilter(request, new MockHttpServletResponse(), chain);

            assertThat(chain.getRequest()).isSameAs(request);
        }
    }

    @Test
    void CloudFront를_거쳐_온_프로브_요청은_404를_준다() throws Exception {
        for (String path : new String[] {"/livez", "/readyz"}) {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
            request.addHeader(OriginVerifyFilter.HEADER, "s3cret");
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain chain = new MockFilterChain();

            filter.doFilter(request, response, chain);

            assertThat(response.getStatus()).isEqualTo(404);
            assertThat(chain.getRequest()).isNull();
        }
    }

    @Test
    void 비밀값이_비어_있으면_시작하지_않는다() {
        assertThatThrownBy(() -> new OriginVerifyFilter(" "))
            .isInstanceOf(IllegalStateException.class);
    }
}
