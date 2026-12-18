package railcurve;

import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.impl.metadata.*;

public final class PackageCheck {
    public static void main(String[] args) throws Exception {
        var versions=Map.of("minecraft","26.3","java","25","fabricloader","0.19.5","axiom","6.1.3","fabric-api","0.164.0+26.3");
        try(var jar=new JarFile(args[0])){
            var meta=ModMetadataParser.parseMetadata(jar.getInputStream(jar.getEntry("fabric.mod.json")),
                args[0],List.of(),new VersionOverrides(),new DependencyOverrides(Path.of("build")),false);
            if(!meta.getId().equals("railcurve")||meta.getEntrypoints("client").size()!=1)throw new AssertionError();
            String init=meta.getEntrypoints("client").getFirst().getValue();
            if(jar.getEntry(init.replace('.','/')+".class")==null)throw new AssertionError(init);
            for(var dep:meta.getDependencies()){
                if(!dep.matches(Version.parse(versions.get(dep.getModId()))))throw new AssertionError(dep.toString());
            }
            for(var e:Collections.list(jar.entries())){
                if(e.getName().endsWith(".class")&&!e.getName().startsWith("railcurve/"))throw new AssertionError(e.getName());
            }
            System.out.println(meta.getName()+" "+meta.getVersion()+" | "+meta.getEnvironment()+" | "+init+" | dependencies PASS");
        }
    }
}
