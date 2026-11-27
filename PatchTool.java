import org.objectweb.asm.*;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/**
 * TaCZ creative-tab fix patcher.
 *
 * Applies the "rebuild vanilla creative tabs after TaCZ re-indexes its gun packs"
 * patch to an official tacz-forge-1.20.1-1.2.0-hotfix.jar without recompiling TaCZ.
 *
 * Usage: java -jar tacz-creativetabfix.jar <tacz.jar> [out.jar]
 * Default output: <tacz.jar without .jar>-tabfix.jar
 */
public class PatchTool {

    static final String TARGET = "com/tacz/guns/client/resource/ClientIndexManager";
    static final String REFRESHER = "com/tacz/guns/client/resource/CreativeTabRefresher";
    static final String REFRESHER_RESOURCE = "/" + REFRESHER + ".class";

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.out.println("usage: java -jar tacz-creativetabfix.jar <tacz.jar> [out.jar]");
            System.exit(2);
        }
        Path in = Paths.get(args[0]).toAbsolutePath();
        if (!Files.isRegularFile(in)) {
            System.out.println("input not found: " + in);
            System.exit(2);
        }
        Path out = args.length >= 2
                ? Paths.get(args[1]).toAbsolutePath()
                : Paths.get(in.toString().replaceFirst("\\.jar$", "") + "-tabfix.jar");
        if (out.equals(in)) {
            System.out.println("refusing to overwrite the input jar");
            System.exit(2);
        }

        byte[] refresher;
        try (InputStream rs = PatchTool.class.getResourceAsStream(REFRESHER_RESOURCE)) {
            if (rs == null) {
                System.out.println("internal error: refresher class missing from patcher jar");
                System.exit(3);
                return;
            }
            refresher = readAll(rs);
        }

        boolean patched = false;
        int copied = 0;
        try (ZipFile zf = new ZipFile(in.toFile());
             ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(out))) {
            Enumeration<? extends ZipEntry> en = zf.entries();
            while (en.hasMoreElements()) {
                ZipEntry e = en.nextElement();
                byte[] data = readAll(zf.getInputStream(e));
                if (e.getName().equals(TARGET + ".class")) {
                    byte[] patchedBytes = patchClass(data);
                    if (patchedBytes == null) {
                        System.out.println("error: reload()V not found in " + e.getName());
                        System.exit(4);
                    }
                    data = patchedBytes;
                    patched = true;
                }
                ZipEntry ne = new ZipEntry(e.getName());
                if (e.getTime() != -1) {
                    ne.setTime(e.getTime());
                }
                zos.putNextEntry(ne);
                zos.write(data);
                zos.closeEntry();
                copied++;
            }
            if (!patched) {
                System.out.println("error: " + TARGET + ".class not found, is this a TaCZ 1.20.1 jar?");
                System.exit(4);
            }
            ZipEntry ne = new ZipEntry(REFRESHER + ".class");
            ne.setTime(System.currentTimeMillis());
            zos.putNextEntry(ne);
            zos.write(refresher);
            zos.closeEntry();
            copied++;
        }

        System.out.println("patched: " + in.getFileName());
        System.out.println("output : " + out);
        System.out.println("entries: " + copied);
        System.out.println("sha256 : " + sha256(out));
    }

    static byte[] patchClass(byte[] bytes) {
        ClassReader cr = new ClassReader(bytes);
        ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_MAXS);
        final boolean[] found = {false};
        ClassVisitor cv = new ClassVisitor(Opcodes.ASM9, cw) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                MethodVisitor mv = super.visitMethod(access, name, desc, sig, ex);
                if (!name.equals("reload") || !desc.equals("()V")) {
                    return mv;
                }
                found[0] = true;
                return new MethodVisitor(Opcodes.ASM9, mv) {
                    @Override
                    public void visitInsn(int opcode) {
                        if (opcode == Opcodes.RETURN) {
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, REFRESHER, "schedule", "()V", false);
                        }
                        super.visitInsn(opcode);
                    }
                };
            }
        };
        cr.accept(cv, 0);
        return found[0] ? cw.toByteArray() : null;
    }

    static String sha256(Path p) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(p)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                md.update(buf, 0, n);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) {
            sb.append(String.format("%02X", b));
        }
        return sb.toString();
    }

    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }
}
