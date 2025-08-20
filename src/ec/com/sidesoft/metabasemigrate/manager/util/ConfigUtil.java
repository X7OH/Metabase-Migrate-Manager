package ec.com.sidesoft.metabasemigrate.manager.util;

import java.io.File;
import java.io.FileInputStream;
import java.util.Properties;

import org.apache.log4j.Logger;

public class ConfigUtil {
    private static Logger log = Logger.getLogger(ConfigUtil.class);

    public static Properties getMetabseProperties() {
		Properties props = new Properties();
		String workingDir = System.getProperty("user.dir");
//		 String workingDir = "/home/david/Documentos/Metabase Ejecutable/";
//			System.out.println(workingDir);
		
		try {
			File propertiesFile = new File(workingDir + "/Config/Metabase.properties");
			
			if (!propertiesFile.exists()) {
				propertiesFile = new File(workingDir + "/Config/Metabase.properties");
			}
			props.load(new FileInputStream(propertiesFile));
		} catch (Exception e) {
			System.out.println("Error while obtaining the Metabase.properties file");
			e.printStackTrace();
		}

	    return props;
	}
}