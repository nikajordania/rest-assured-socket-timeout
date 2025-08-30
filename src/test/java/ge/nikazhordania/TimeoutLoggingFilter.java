package ge.nikazhordania;

import io.restassured.filter.Filter;
import io.restassured.filter.FilterContext;
import io.restassured.filter.log.LogDetail;
import io.restassured.filter.log.UrlDecoder;
import io.restassured.internal.print.RequestPrinter;
import io.restassured.response.Response;
import io.restassured.specification.FilterableRequestSpecification;
import io.restassured.specification.FilterableResponseSpecification;
import org.apache.commons.lang3.Validate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.SocketTimeoutException;
import java.nio.charset.Charset;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;

import static io.restassured.filter.log.LogDetail.ALL;
import static io.restassured.filter.log.LogDetail.STATUS;

public class TimeoutLoggingFilter implements Filter {
    private static final Logger timeoutLogger = LogManager.getLogger("TimeoutLogger");

    private static final boolean SHOW_URL_ENCODED_URI = true;
    private final LogDetail logDetail;
    private final PrintStream stream;
    private final boolean shouldPrettyPrint;
    private final boolean showUrlEncodedUri;
    private final Set<String> blacklistedHeaders;
    private final Set<LogDetail> logDetailSet = new HashSet<>();

    public TimeoutLoggingFilter() {
        this(ALL, System.out);
    }

    public TimeoutLoggingFilter(LogDetail logDetail) {
        this(logDetail, System.out);
    }


    public TimeoutLoggingFilter(PrintStream printStream) {
        this(ALL, printStream);
    }


    public TimeoutLoggingFilter(LogDetail logDetail, PrintStream stream) {
        this(logDetail, true, stream);
    }



    public TimeoutLoggingFilter(LogDetail logDetail, boolean shouldPrettyPrint, PrintStream stream) {
        this(logDetail, shouldPrettyPrint, stream, SHOW_URL_ENCODED_URI);
    }


    public TimeoutLoggingFilter(LogDetail logDetail, boolean shouldPrettyPrint, PrintStream stream, boolean showUrlEncodedUri) {
        this(logDetail, shouldPrettyPrint, stream, showUrlEncodedUri, new TreeSet<>(String.CASE_INSENSITIVE_ORDER));
    }


    public TimeoutLoggingFilter(LogDetail logDetail, boolean shouldPrettyPrint, PrintStream stream, boolean showUrlEncodedUri, Set<String> blacklistedHeaders) {
        Validate.notNull(stream, "Print stream cannot be null");
        Validate.notNull(blacklistedHeaders, "Blacklisted headers cannot be null");
        Validate.notNull(logDetail, "Log details cannot be null");
        if (logDetail == STATUS) {
            throw new IllegalArgumentException(String.format("%s is not a valid %s for a request.", STATUS, LogDetail.class.getSimpleName()));
        }
        this.stream = stream;
        this.logDetail = logDetail;
        TreeSet<String> caseInsensitiveBlacklistedHeaders = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        caseInsensitiveBlacklistedHeaders.addAll(blacklistedHeaders);
        this.blacklistedHeaders = caseInsensitiveBlacklistedHeaders;
        this.shouldPrettyPrint = shouldPrettyPrint;
        this.showUrlEncodedUri = showUrlEncodedUri;
    }


    public Response filter(FilterableRequestSpecification requestSpec,
                           FilterableResponseSpecification responseSpec,
                           FilterContext ctx) {

        String uri = requestSpec.getURI();
        if (!showUrlEncodedUri) {
            uri = UrlDecoder.urlDecode(
                    uri,
                    Charset.forName(requestSpec.getConfig()
                            .getEncoderConfig()
                            .defaultQueryParameterCharset()),
                    true
            );
        }

        try {
            if (logDetailSet.isEmpty()) {
                RequestPrinter.print(requestSpec, requestSpec.getMethod(), uri, logDetail, blacklistedHeaders, stream, shouldPrettyPrint);
            } else {
                RequestPrinter.print(requestSpec, requestSpec.getMethod(), uri, logDetailSet, blacklistedHeaders, stream, shouldPrettyPrint);
            }

            return ctx.next(requestSpec, responseSpec);

        } catch (Exception e) {
            Throwable root = getRootCause(e);

            if (root instanceof SocketTimeoutException) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                PrintStream ps = new PrintStream(baos, true);

                if (logDetailSet.isEmpty()) {
                    RequestPrinter.print(requestSpec, requestSpec.getMethod(), uri, logDetail, blacklistedHeaders, ps, shouldPrettyPrint);
                } else {
                    RequestPrinter.print(requestSpec, requestSpec.getMethod(), uri, logDetailSet, blacklistedHeaders, ps, shouldPrettyPrint);
                }

                timeoutLogger.error("=== Timeout occurred ===\nRequest:\n{}\nStacktrace:\n{}",
                        baos.toString(),
                        getStackTrace(root));
            }

            throw e;
        }
    }

    private Throwable getRootCause(Throwable t) {
        Throwable result = t;
        while (result.getCause() != null && result.getCause() != result) {
            result = result.getCause();
        }
        return result;
    }

    private String getStackTrace(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }
}
