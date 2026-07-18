package com.dailycollection.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.dailycollection.common.constants.RequestConstants;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @Test
    void generatesRequestIdWhenHeaderIsMissing() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        String requestId = response.getHeader(RequestConstants.REQUEST_ID_HEADER);
        assertThat(requestId).isNotBlank();
        assertThat(request.getAttribute(RequestConstants.REQUEST_ID_HEADER)).isEqualTo(requestId);
    }

    @Test
    void preservesSafeClientRequestId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(RequestConstants.REQUEST_ID_HEADER, "client-request_123");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(RequestConstants.REQUEST_ID_HEADER))
            .isEqualTo("client-request_123");
    }

    @Test
    void replacesUnsafeClientRequestId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(RequestConstants.REQUEST_ID_HEADER, "unsafe\nrequest");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(RequestConstants.REQUEST_ID_HEADER))
            .isNotEqualTo("unsafe\nrequest")
            .isNotBlank();
    }
}
