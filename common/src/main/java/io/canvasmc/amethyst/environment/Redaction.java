package io.canvasmc.amethyst.environment;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Hides personal info in text that goes into reports: usernames in home paths, IP addresses and access tokens. The
 * patterns come from mclogs, <a href="https://github.com/aternosorg/mclogs">mclo.gs</a> (MIT, Aternos GmbH)
 */
public final class Redaction {
    private static final String IPV6 =
        "(?<=^|\\W)((([0-9A-Fa-f]{1,4}:){7}([0-9A-Fa-f]{1,4}|:))|(([0-9A-Fa-f]{1,4}:){6}(:[0-9A-Fa-f]{1,4}|"
        + "((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3})|:))|"
        + "(([0-9A-Fa-f]{1,4}:){5}(((:[0-9A-Fa-f]{1,4}){1,2})|:((25[0-5]|2[0-4]\\d|1\\d\\d|"
        + "[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3})|:))|"
        + "(([0-9A-Fa-f]{1,4}:){4}(((:[0-9A-Fa-f]{1,4}){1,3})|((:[0-9A-Fa-f]{1,4})?:((25[0-5]|2[0-4]\\d|1\\d\\d|"
        + "[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3}))|:))|"
        + "(([0-9A-Fa-f]{1,4}:){3}(((:[0-9A-Fa-f]{1,4}){1,4})|((:[0-9A-Fa-f]{1,4}){0,2}:((25[0-5]|2[0-4]\\d|"
        + "1\\d\\d|[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3}))|:))|"
        + "(([0-9A-Fa-f]{1,4}:){2}(((:[0-9A-Fa-f]{1,4}){1,5})|((:[0-9A-Fa-f]{1,4}){0,3}:((25[0-5]|2[0-4]\\d|"
        + "1\\d\\d|[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3}))|:))|"
        + "(([0-9A-Fa-f]{1,4}:){1}(((:[0-9A-Fa-f]{1,4}){1,6})|((:[0-9A-Fa-f]{1,4}){0,4}:((25[0-5]|2[0-4]\\d|"
        + "1\\d\\d|[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)){3}))|:))|(:(((:[0-9A-Fa-f]{1,4}){1,7})|"
        + "((:[0-9A-Fa-f]{1,4}){0,5}:((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)(\\.(25[0-5]|2[0-4]\\d|1\\d\\d|"
        + "[1-9]?\\d)){3}))|:)))(%.+)?(?=$|\\W)";

    private static final List<Rule> RULES = List.of(
        rule("C:\\\\Users\\\\[^\\\\]+\\\\", "C:\\Users\\********\\"), // windows
        rule("C:\\\\\\\\Users\\\\\\\\[^\\\\\\\\]+\\\\\\\\", "C:\\\\Users\\\\********\\\\"), // windows, escaped
        rule("C:/Users/[^/]+/", "C:/Users/********/"), // windows, forward slashes
        rule("(?<!\\w)/home/[^/]+/", "/home/********/"), // linux
        rule("(?<!\\w)/Users/[^/]+/", "/Users/********/"), // macos
        rule("USERNAME=\\w+", "USERNAME=********"), // environment variable
        rule(
            "(?<!version:? )(?<!([0-9]|-|\\w))([0-9]{1,3}\\.){3}[0-9]{1,3}(?![0-9])",
            "**.**.**.**",
            "127\\.[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}",
            "0\\.0\\.0\\.0",
            "1\\.[01]\\.[01]\\.1",
            "8\\.8\\.[84]\\.[84]"
        ), // ipv4
        rule(IPV6, "****:****:****:****:****:****:****:****", "[0:]+1?"),
        rule("\\(Session ID is token:[^:]+:[^)]+\\)", "(Session ID is token:****************:****************)"),
        rule("--accessToken [^ ]+", "--accessToken ****************:****************"),
        rule("\"authToken\":\"[^\"]+\"", "\"authToken\":\"****************\""),
        rule("\"refreshToken\":\"[^\"]+\"", "\"refreshToken\":\"****************\"")
    );

    private Redaction() {
    }

    public static String redact(final String text) {
        String out = text;
        for (final Rule rule : RULES) {
            out = rule.apply(out);
        }

        return out;
    }

    private static Rule rule(final String pattern, final String replacement, final String... exemptions) {
        return new Rule(
            Pattern.compile(pattern, Pattern.CASE_INSENSITIVE),
            Matcher.quoteReplacement(replacement),
            Stream.of(exemptions).map(Pattern::compile).toList()
        );
    }

    private record Rule(Pattern pattern, String replacement, List<Pattern> exemptions) {
        String apply(final String text) {
            return pattern.matcher(text).replaceAll((match) -> exempt(match.group())
                ? Matcher.quoteReplacement(match.group())
                : replacement
            );
        }

        private boolean exempt(final String found) {
            return exemptions.stream().anyMatch((exemption) -> exemption.matcher(found).matches());
        }
    }
}
