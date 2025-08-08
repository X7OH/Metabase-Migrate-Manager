package ec.com.sidesoft.metabasemigrate.manager.util;

import java.io.File;
import java.io.FileInputStream;
import java.util.Properties;

import org.apache.log4j.Logger;



public class ConfigUtil {
	private static Logger log = Logger.getLogger(ConfigUtil.class);


	public static Properties getMetabseProperties() {
		Properties props = new Properties();
//		String workingDir = System.getProperty("user.dir");
		 String workingDir = "/opt/openbravo/estandar/lib/runtime";
//		writeProcessLog("Se inicio la Obtenecion de los recursos Utils", null, false);
		
		try {
			File propertiesFile = new File(workingDir + "/config/Metabase.properties");
			if (!propertiesFile.exists()) {
				propertiesFile = new File(workingDir + "/../../config/Metabase.properties");
			}
			props.load(new FileInputStream(propertiesFile));
		} catch (Exception e) {
			System.out.println("Error while obtaining the Metabase.properties file");
			e.printStackTrace();
		}

	    return props;
	}
	
	
	public static Properties getOpenbravoProperties() {
		Properties props = new Properties();
//		String workingDir = System.getProperty("user.dir");
		 String workingDir = "/opt/openbravo/estandar/lib/runtime";
		
		try {
			File propertiesFile = new File(workingDir + "/config/Openbravo.properties");
			if (!propertiesFile.exists()) {
				propertiesFile = new File(workingDir + "/../../config/Openbravo.properties");
			}
			props.load(new FileInputStream(propertiesFile));
		} catch (Exception e) {
			e.printStackTrace();
		}

	    return props;
	}
	
}
