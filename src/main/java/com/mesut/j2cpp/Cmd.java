package com.mesut.j2cpp;

import com.mesut.j2cpp.map.Mapper;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

public class Cmd {

    public static final int OK = 0;
    public static final int FAILED = 1;
    public static final int USAGE = 2;

    /**
     * Compatibility entry point. Prefer {@link #execute(String[])} when the
     * caller needs the exit status; this method never terminates the JVM so it
     * stays usable from tests and embedding code.
     */
    public static void main(String[] args) {
        execute(args);
    }

    /** Run the converter and return a process exit status. */
    public static int execute(String[] args) {
        if (args.length == 0) {
            usage();
            return USAGE;
        }
        String srcDir = null;
        String destDir = null;
        boolean stats = false;
        List<String> cp = new ArrayList<>();
        List<String> mappers = new ArrayList<>();
        List<String> includeClasses = new ArrayList<>();
        List<String> excludeClasses = new ArrayList<>();
        List<String> includeDirs = new ArrayList<>();
        List<String> excludeDirs = new ArrayList<>();
        List<String> mapperNames = new ArrayList<>();
        boolean mappersFlag = false;
        boolean noMappersFlag = false;
        int status = OK;
        //a CLI invocation always starts from the documented default; flags
        //below can switch modes explicitly
        Config.useMappers = Config.DEFAULT_USE_MAPPERS;

        try {
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if (arg.startsWith("-mappers=")) {
                    mappersFlag = true;
                    for (String name : arg.substring("-mappers=".length()).split(",")) {
                        if (!name.trim().isEmpty()) mapperNames.add(name.trim());
                    }
                    continue;
                }
                switch (arg) {
                    case "-help":
                    case "--help":
                        usage();
                        return OK;
                    case "-src":
                    case "-source":
                        srcDir = value(args, i, arg);
                        i++;
                        break;
                    case "-output":
                    case "-out":
                        destDir = value(args, i, arg);
                        i++;
                        break;
                    case "-cp":
                    case "-classpath":
                        cp.add(value(args, i, arg));
                        i++;
                        break;
                    case "-mapper":
                        mappers.add(value(args, i, arg));
                        i++;
                        break;
                    case "-include-class":
                        includeClasses.add(value(args, i, arg));
                        i++;
                        break;
                    case "-exclude-class":
                        excludeClasses.add(value(args, i, arg));
                        i++;
                        break;
                    case "-include-dir":
                        includeDirs.add(value(args, i, arg));
                        i++;
                        break;
                    case "-exclude-dir":
                        excludeDirs.add(value(args, i, arg));
                        i++;
                        break;
                    case "-stats":
                        stats = true;
                        break;
                    case "-mappers":
                        mappersFlag = true;
                        break;
                    case "-no-mappers":
                    case "-nomap":
                        noMappersFlag = true;
                        break;
                    default:
                        System.err.println("unknown option: " + arg);
                        status = USAGE;
                        break;
                }
            }
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            usage();
            return USAGE;
        }

        if (srcDir == null) {
            System.err.println("missing source path (-src)");
            status = USAGE;
        }
        if (destDir == null) {
            System.err.println("missing output path (-out)");
            status = USAGE;
        }
        if (srcDir == null || destDir == null) {
            usage();
            return USAGE;
        }
        if (!new File(srcDir).isDirectory()) {
            System.err.println("source path is not a directory: " + srcDir);
            usage();
            return USAGE;
        }
        if (mappersFlag && noMappersFlag) {
            System.err.println("choose either -mappers or -no-mappers");
            return USAGE;
        }
        //JRE mode is the documented default; a custom mapper also implies mapper
        //mode, while -no-mappers always wins as an explicit choice
        if (noMappersFlag) {
            Config.useMappers = false;
        }
        else if (mappersFlag || !mappers.isEmpty()) {
            Config.useMappers = true;
        }
        else {
            Config.useMappers = Config.DEFAULT_USE_MAPPERS;
        }

        //resolve after parsing so -mapper can appear before -src
        try {
            //drop mappings left over from an earlier conversion in this JVM
            Mapper.reset();
            if (Config.useMappers) {
                //load built-ins first, then user mappers so custom JSON can override
                Mapper.instance.initMappers(mapperNames.isEmpty() ? null : new LinkedHashSet<>(mapperNames));
                for (String path : mappers) {
                    Mapper.instance.addMapper(findMapper(path, srcDir).getAbsolutePath());
                }
            }
            else if (!mappers.isEmpty()) {
                System.err.println("warning: -mapper ignored because mappers are disabled (-no-mappers)");
            }

            Converter converter = new Converter(srcDir, destDir);
            for (String cls : includeClasses) converter.getFilter().addIncludeClass(cls);
            for (String cls : excludeClasses) converter.getFilter().addExcludeClass(cls);
            for (String dir : includeDirs) converter.getFilter().addIncludeDir(dir);
            for (String dir : excludeDirs) converter.getFilter().addExcludeDir(dir);
            if (cp.isEmpty()) {
                System.out.println("converting without classpath");
            }
            else {
                converter.classpath.addAll(cp);
            }
            if (stats) {
                converter.stats();
            }
            else {
                converter.convert();
                if (converter.failed) {
                    status = FAILED;
                }
            }
        } catch (Exception e) {
            //argument and setup failures must produce a non-zero exit status
            e.printStackTrace();
            System.err.println("conversion failed: " + e.getMessage());
            status = FAILED;
        }
        return status;
    }

    private static String value(String[] args, int i, String option) {
        if (i + 1 >= args.length) {
            throw new IllegalArgumentException("missing value for " + option);
        }
        return args[i + 1];
    }

    private static File findMapper(String path, String srcDir) {
        File file = new File(path);
        if (file.exists()) return file;
        File inSource = new File(srcDir, path);
        if (inSource.exists()) return inSource;
        throw new IllegalArgumentException("mapper not found: " + path);
    }

    static void usage() {
        System.out.println("usage: j2cpp -src <sourcedir> -output <outputdir> -cp <path>\n");
        System.out.println("Options:");
        System.out.println("-source, -src       source directory to be converted");
        System.out.println("-output, -out,      output directory to write c++ .h and .cpp files");
        System.out.println("-cp, --classpath    jar file or source directory for classpath, can be multiple");
        System.out.println("-mapper <path>      additional mapper json, resolved relative to cwd or source dir");
        System.out.println("-include-class <fqn> only convert the given class (repeatable)");
        System.out.println("-exclude-class <fqn> skip the given class (repeatable)");
        System.out.println("-include-dir <pkg>   only convert the given package/directory (repeatable)");
        System.out.println("-exclude-dir <pkg>   skip the given package/directory (repeatable)");
        System.out.println("-stats              collect statistics instead of converting");
        System.out.println("-mappers            use native C++ types (std::string, std::vector, ...)");
        System.out.println("                    instead of the Java runtime headers");
        System.out.println("-mappers=a,b        only load the named bundled mappers (default: all)");
        System.out.println("-no-mappers         keep java types and use the jre runtime (default)");
    }
}
