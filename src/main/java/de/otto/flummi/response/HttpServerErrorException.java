package de.otto.flummi.response;

import org.asynchttpclient.Response;

public class HttpServerErrorException extends RuntimeException {

    private final int statusCode;
    private final String statusText;
    private final String responseBody;

    public HttpServerErrorException(int statusCode, String statusText, String responseBody) {
        super("HTTP Error " + statusCode + " " + statusText + ": " + responseBody);
        this.statusCode = statusCode;
        this.statusText = statusText;
        this.responseBody = responseBody;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getStatusText() {
        return statusText;
    }

    public String getResponseBody() {
        return responseBody;
    }

    /**
     * Factory method to create exception from HTTP response
     * Refactoring: Moved from RequestBuilderUtil to improve cohesion
     * @param response HTTP response
     * @return HttpServerErrorException instance
     */
    public static HttpServerErrorException fromResponse(Response response) {
        return new HttpServerErrorException(
                response.getStatusCode(),
                response.getStatusText(),
                new String(response.getResponseBodyAsBytes())
        );
    }
}