import config.AppConfig;
import config.OpenApiConfig;
import config.WebMvcConfig;
import jakarta.servlet.DispatcherType;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import web.TransactionLoggingFilter;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumSet;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GymCrmApplication {

    private static final Logger log = LoggerFactory.getLogger(GymCrmApplication.class);

    public static void main(String[] args) throws Exception {
        Properties props = loadProperties();
        int port = Integer.parseInt(System.getProperty("server.port", props.getProperty("server.port", "8080")));
        String contextPath = props.getProperty("server.context-path", "");

        Tomcat tomcat = new Tomcat();
        tomcat.setPort(port);
        tomcat.getConnector();

        File baseDir = new File(System.getProperty("java.io.tmpdir"), "gym-crm-tomcat");
        if (!baseDir.exists() && !baseDir.mkdirs()) {
            throw new IllegalStateException("Unable to create Tomcat base directory: " + baseDir);
        }

        ClassLoader appClassLoader = GymCrmApplication.class.getClassLoader();

        Context context = tomcat.addContext(contextPath, baseDir.getAbsolutePath());
        context.setParentClassLoader(appClassLoader);

        AnnotationConfigWebApplicationContext appContext = new AnnotationConfigWebApplicationContext();
        appContext.setClassLoader(appClassLoader);
        appContext.register(AppConfig.class, WebMvcConfig.class, OpenApiConfig.class);

        FilterDef filterDef = new FilterDef();
        filterDef.setFilterName("transactionLoggingFilter");
        filterDef.setFilter(new TransactionLoggingFilter());
        context.addFilterDef(filterDef);

        FilterMap filterMap = new FilterMap();
        filterMap.setFilterName("transactionLoggingFilter");
        filterMap.addURLPattern("/*");
        for (DispatcherType type : EnumSet.of(DispatcherType.REQUEST)) {
            filterMap.setDispatcher(type.name());
        }
        context.addFilterMap(filterMap);

        DispatcherServlet dispatcherServlet = new DispatcherServlet(appContext);
        Tomcat.addServlet(context, "dispatcher", dispatcherServlet).setLoadOnStartup(1);
        context.addServletMappingDecoded("/", "dispatcher");

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Shutting down Gym CRM server...");
            try {
                tomcat.stop();
                appContext.close();
            } catch (Exception ex) {
                log.error("Error during server shutdown", ex);
            }
        }));

        tomcat.start();
        String baseUrl = "http://localhost:" + port + contextPath;
        log.info("Gym CRM REST API started at {}", baseUrl);
        log.info("Swagger UI available at {}/swagger-ui/index.html", baseUrl);
        log.info("OpenAPI JSON available at {}/v3/api-docs", baseUrl);
        tomcat.getServer().await();
    }

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("\\$\\{([^:}]+)(?::([^}]*))?}");

    private static Properties loadProperties() throws IOException {
        Properties envProps = new Properties();
        File envFile = new File(".env");
        if (envFile.isFile()) {
            try (InputStream envIn = new FileInputStream(envFile)) {
                envProps.load(envIn);
            }
        }

        Properties props = new Properties();
        try (InputStream in = GymCrmApplication.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (in != null) {
                props.load(in);
            }
        }

        for (String key : props.stringPropertyNames()) {
            props.setProperty(key, resolvePlaceholders(props.getProperty(key), envProps));
        }
        return props;
    }

    private static String resolvePlaceholders(String value, Properties envProps) {
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(value);
        StringBuilder resolved = new StringBuilder();
        while (matcher.find()) {
            String varName = matcher.group(1);
            String defaultValue = matcher.group(2) != null ? matcher.group(2) : "";
            String replacement = System.getProperty(varName);
            if (replacement == null) {
                replacement = System.getenv(varName);
            }
            if (replacement == null) {
                replacement = envProps.getProperty(varName);
            }
            if (replacement == null) {
                replacement = defaultValue;
            }
            matcher.appendReplacement(resolved, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(resolved);
        return resolved.toString();
    }
}
