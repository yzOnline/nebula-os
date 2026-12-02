import java.io.PrintStream;
import java.io.FileOutputStream;
import java.io.UnsupportedEncodingException;

/**
 * 星云 OS 2.0.2 Java 桌面桥。
 * C# 主界面启动时读取本进程输出，获得应用目录和引擎元数据。
 */
public final class NebulaBridge {
    private static PrintStream out;

    private static void line(String s) {
        out.println(s);
    }

    public static void main(String[] args) {
        try {
            out = new PrintStream(new FileOutputStream(java.io.FileDescriptor.out), true, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            out = System.out;
        }

        line("HELLO|NebulaOS Java Bridge|2.0.2");
        line("ENGINE|微光引擎|1|低开销|静态壁纸与基础窗口");
        line("ENGINE|流光引擎|2|均衡|动画与半透明");
        line("ENGINE|星轨引擎|3|动态|动态壁纸与图标视差");
        line("ENGINE|深空引擎|4|高性能|多窗口合成与模糊");
        line("ENGINE|奇点引擎|5|极限|全量渲染与高帧率");
        line("APP|此电脑|管理电脑设备、驱动器和常用位置|▣|thispc");
        line("APP|资源管理器|浏览文件和文件夹|▤|explorer");
        line("APP|引擎中心|切换 NebulaCore 渲染引擎|▲|engine");
        line("APP|设置|壁纸、权限等级与系统选项|设|settings");
        line("APP|关于系统|版本、语言栈与开发者模式|ⓘ|about");
        line("APP|记事本|编辑与保存文本|记|notepad");
        line("APP|计算器|四则运算与括号|▦|calculator");
        line("END|OK");
    }
}
