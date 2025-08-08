package ec.com.sidesoft.metabasemigrate.manager.util;

import java.util.Properties;

import org.apache.log4j.Level;
import org.apache.log4j.LogManager;
import org.apache.log4j.Logger;
import org.apache.log4j.PropertyConfigurator;

public class LoggerUtil {
	private Logger log = Logger.getLogger(((Object) ((Object) this)).getClass());

	public void initLogging() {
		Properties props = new Properties();
		String level = (Level.INFO.toString()).toUpperCase();
		props.setProperty("log4j.rootCategory", level + ",A");
		props.setProperty("log4j.appender.A", "org.apache.log4j.ConsoleAppender");
		props.setProperty("log4j.appender.A.layout", "org.apache.log4j.PatternLayout");
		props.setProperty("log4j.appender.A.layout.ConversionPattern", "%m%n");
		props.setProperty("log4j.logger.org.apache.commons", "WARN");
		LogManager.resetConfiguration();
		PropertyConfigurator.configure((Properties) props);
		this.log = Logger.getLogger(((Object) ((Object) this)).getClass());
	}

}
