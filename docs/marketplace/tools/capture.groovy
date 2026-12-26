// Fixed screenshot scenario for the Structura Marketplace images. capture.sh copies it to the
// sandbox IDE's startup scripts, which run it once when the demo project opens. It paints IDE
// windows to PNG under build/marketplace/shots/raw and reads nothing from outside.
import com.intellij.ide.plugins.PluginManagerCore
import com.intellij.ide.projectView.ProjectView
import com.intellij.notification.Notification
import com.intellij.notification.NotificationsManager
import com.intellij.openapi.actionSystem.ActionGroup
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.OpenFileDescriptor
import com.intellij.openapi.options.ShowSettingsUtil
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.wm.ToolWindowManager
import com.intellij.openapi.wm.WindowManager
import com.intellij.util.ui.tree.TreeUtil

import javax.imageio.ImageIO
import javax.swing.*
import java.awt.*
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage

final String ROOT = "@@ROOT@@"
final String ONLY = "@@ONLY@@"
final String W = "$ROOT/build/marketplace"
final String P = "@@DEMO@@"
final File OUT = new File("$W/shots/raw")
final File LOG = new File("$W/shots/capture.log")
LOG.text = ""
final File GEOM = new File("$W/shots/geometry.txt")
if (!ONLY) GEOM.text = ""

def project = IDE.project
def app = ApplicationManager.application
def CL = PluginManagerCore.plugins.find { it.name == "Structura" }.pluginClassLoader
final String PKG = "com.github.palmerovicdev.structura"
def say = { String m -> LOG << "${java.time.LocalTime.now()} $m\n" }
def edt = { Closure c -> def r = null; app.invokeAndWait({ r = c() } as Runnable, ModalityState.any()); r }
// Changes to files and editors need a write-safe context, which any() is not. Only without open dialogs.
def edtWrite = { Closure c -> def r = null; app.invokeAndWait({ r = c() } as Runnable, ModalityState.nonModal()); r }
def later = { Closure c -> app.invokeLater({ c() } as Runnable, ModalityState.any()) }
def pause = { long ms -> Thread.sleep(ms) }
def cls = { String n -> CL.loadClass(n) }

def field = { Object obj, String name ->
    def c = obj.getClass()
    while (c != null) {
        try { def f = c.getDeclaredField(name); f.accessible = true; return f.get(obj) }
        catch (NoSuchFieldException ignored) { c = c.superclass }
    }
    throw new NoSuchFieldException(name)
}

def walk
walk = { Component c, java.util.List acc -> acc << c; if (c instanceof Container) c.components.each { walk(it, acc) }; acc }
def all = { Component root -> walk(root, []) }
def textOf = { Component c -> (c.metaClass.respondsTo(c, "getText") ? c.text : null)?.toString() }
def ancestorNamed = { Component c, String part ->
    def p = c
    while (p != null && !p.getClass().name.contains(part)) p = p.parent
    p
}

// ------------------------------------------------------------------ painting

final double SCALE = 2d

def isOwnedBy = { Window w, Window owner ->
    def o = w.owner
    while (o != null) { if (o == owner) return true; o = o.owner }
    false
}

def shadow = { Graphics2D g, int x, int y, int w, int h ->
    def g2 = (Graphics2D) g.create()
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    for (int i = 10; i >= 1; i--) {
        g2.color = new Color(0, 0, 0, 7)
        g2.fill(new RoundRectangle2D.Double(x - i, y - i + 4, w + 2 * i, h + 2 * i, 14 + 2 * i, 14 + 2 * i))
    }
    g2.dispose()
}

def paintComponent = { Graphics2D g, JComponent c ->
    def rm = RepaintManager.currentManager(c)
    def was = rm.doubleBufferingEnabled
    rm.doubleBufferingEnabled = false
    try { c.paint(g) } finally { rm.doubleBufferingEnabled = was }
}

/** Paints [w] (its root pane) and the popups it owns, in root-pane coordinates. */
def shot = { String name, Window w ->
    edt {
        JComponent root = (w instanceof RootPaneContainer) ? ((RootPaneContainer) w).rootPane : (JComponent) w
        Rectangle area = new Rectangle(0, 0, root.width, root.height)
        def origin = root.locationOnScreen
        def owned = Window.windows.findAll { it.isShowing() && it != w && isOwnedBy(it, w) && !(it instanceof Dialog) }
        if (w instanceof Dialog) {
            owned.each { Window p ->
                def l = p.locationOnScreen
                area = area.union(new Rectangle(((int) l.x) - ((int) origin.x) - 24, ((int) l.y) - ((int) origin.y) - 24, p.width + 48, p.height + 48))
            }
        }
        def img = new BufferedImage((int) Math.ceil(area.width * SCALE), (int) Math.ceil(area.height * SCALE), BufferedImage.TYPE_INT_ARGB)
        def g = img.createGraphics()
        g.scale(SCALE, SCALE)
        g.translate(-area.x, -area.y)
        paintComponent(g, root)
        owned.each { Window p ->
            JComponent pr = (p instanceof RootPaneContainer) ? ((RootPaneContainer) p).rootPane : null
            if (pr == null || pr.width < 4 || pr.height < 4) return
            p.validate()
            def loc = pr.locationOnScreen
            int x = loc.x - origin.x, y = loc.y - origin.y
            shadow(g, x, y, pr.width, pr.height)
            def g2 = (Graphics2D) g.create()
            g2.translate(x, y)
            g2.clip(new RoundRectangle2D.Double(0, 0, pr.width, pr.height, 12, 12))
            paintComponent(g2, pr)
            g2.dispose()
            say("  + popup ${p.getClass().simpleName} at $x,$y ${pr.width}x${pr.height}")
        }
        g.dispose()
        ImageIO.write(img, "png", new File(OUT, name + ".png"))
        say("shot $name ${img.width}x${img.height} origin ${area.x},${area.y}")
    }
}

def rectIn = { Component c, JComponent root -> SwingUtilities.convertRectangle(c.parent, c.bounds, root) }
def geom = { String name, Rectangle r -> GEOM << "$name ${r.x} ${r.y} ${r.width} ${r.height}\n" }
def step = { String name, Closure body ->
    if (ONLY && !ONLY.split(",").any { name.contains(it) } && name != "layout") { say("- skip $name"); return }
    try { say("> $name"); body() } catch (Throwable t) {
        def root = t; while (root.cause != null && root.cause != root) root = root.cause
        def where = root.stackTrace.findAll { it.className.startsWith("Script") }.take(3).collect { "line ${it.lineNumber}" }.join(", ")
        say("! $name failed: $root ($where)")
    }
}

// ------------------------------------------------------------------ scenario

Thread.start("structura-shots") {
    try {
        say("waiting for smart mode")
        DumbService.getInstance(project).waitForSmartMode()
        pause(4000)

        def frame = edt { WindowManager.getInstance().getFrame(project) }
        def twm = ToolWindowManager.getInstance(project)
        def fem = FileEditorManager.getInstance(project)
        def settings = app.getService(cls("${PKG}.settings.GeneratorSettings"))
        def file = { String rel -> LocalFileSystem.instance.refreshAndFindFileByPath("$P/$rel") }
        def catalog = { cls("${PKG}.settings.TemplateCatalog").getField("Companion").get(null).load(project) }
        def newDialog = { String template, String folder ->
            edt {
                def c = catalog()
                cls("${PKG}.ui.GenerateDialog").constructors[0].newInstance(project, c, c.find(template), file(folder))
            }
        }
        def newEditor = { String template ->
            edt { cls("${PKG}.settings.TemplateEditorDialog").constructors[0].newInstance(project, catalog().find(template), [] as Set) }
        }
        /** Shows [d], waits until it is laid out, lets [body] change it, paints it and cancels it. */
        def shootDialog = { String name, DialogWrapper d, int width, int height, Closure body = {} ->
            later { d.show() }
            for (int i = 0; i < 40 && !edt { d.window?.showing }; i++) pause(250)
            edt { d.setSize(width, height); body() }
            pause(1500)
            // Without the caret, so that it does not depend on the moment it blinks.
            edt { all(d.window).findAll { it instanceof javax.swing.text.JTextComponent }.each { it.caret.visible = false } }
            shot(name, d.window)
            def request = d.metaClass.respondsTo(d, "request") ? edt { d.request() } : null
            edt { d.close(DialogWrapper.CANCEL_EXIT_CODE) }
            pause(500)
            request
        }
        def openFile = { String rel ->
            edtWrite { fem.openTextEditor(new OpenFileDescriptor(project, file(rel), 1, 0), true) }
            pause(2500)
            edt {
                def editor = fem.selectedTextEditor
                editor.settings.caretRowShown = false
                editor.settings.showIntentionBulb = false
                try { editor.markupModel.setTrafficLightIconVisible(false) } catch (Throwable t) { say("traffic light: $t") }
            }
        }
        def expireNotifications = {
            edt { NotificationsManager.notificationsManager.getNotificationsOfType(Notification, project).each { it.expire() } }
            pause(800)
        }
        def tree = { edt { ProjectView.getInstance(project).currentProjectViewPane.tree } }
        def expandProject = {
            edt { TreeUtil.promiseExpandAll(tree()) }
            pause(1500)
            edt {
                def t = tree()
                // Bottom up, so that collapsing one does not move the others.
                (t.rowCount - 1..0).each { row ->
                    def name = t.getPathForRow(row).lastPathComponent.toString()
                    if (name in [".idea", "checkout"]) t.collapseRow(row)
                }
            }
            pause(500)
        }

        step("layout") {
            // The project is created again for each capture and the IDE remembers the previous one.
            edtWrite { com.intellij.openapi.vfs.VfsUtil.markDirtyAndRefresh(false, true, true, file("")) }
            edt {
                all(frame.rootPane).findAll { c ->
                    def t = textOf(c) ?: c.accessibleContext?.accessibleName
                    t != null && t.toString().contains("Unlock Ultimate")
                }.each { c -> c.visible = false }
                frame.extendedState = Frame.NORMAL
                frame.setSize(1280, 740)
                frame.setLocation(60, 60)
                twm.toolWindowIds.each { id -> if (id != "Project") twm.getToolWindow(id)?.hide() }
                fem.openFiles.each { fem.closeFile(it) }
                try { com.intellij.codeInsight.codeVision.settings.CodeVisionSettings.getInstance().codeVisionEnabled = false } catch (Throwable t) { say("codevision: $t") }
                try { com.intellij.codeInsight.hints.InlayHintsSettings.instance().setEnabledGlobally(false) } catch (Throwable t) { say("inlay: $t") }
                try {
                    def ui = com.intellij.ide.ui.UISettings.getInstance()
                    ui.showNavigationBar = false
                    ui.fireUISettingsChanged()
                } catch (Throwable t) { say("navbar: $t") }
                settings.state.userTemplates = null
                twm.getToolWindow("Project").show()
            }
            pause(1000)
            openFile("src/orders/domain/model/order.ts")
            expireNotifications()
            say("user interface: ${UIManager.lookAndFeel.name}, windows ${edt { Window.windows.findAll { it.showing }.collect { it.getClass().simpleName } }}")
        }

        step("menu") {
            expandProject()
            edt { ProjectView.getInstance(project).select(null, file("src/orders"), true) }
            pause(1200)
            edt {
                def group = (ActionGroup) ActionManager.instance.getAction(PKG)
                def t = tree()
                def menu = ActionManager.instance.createActionPopupMenu("ProjectViewPopup", group)
                menu.setTargetComponent(t)
                def r = t.getPathBounds(t.selectionPath)
                menu.component.show(t, (int) r.x + 130, (int) r.y + 10)
            }
            pause(2000)
            // The real mouse may be over an item.
            edt {
                def path = MenuSelectionManager.defaultManager().selectedPath
                if (path.length > 1) MenuSelectionManager.defaultManager().selectedPath = [path[0]] as MenuElement[]
            }
            shot("menu", frame)
            geom("menu", edt {
                def popup = MenuSelectionManager.defaultManager().selectedPath ? MenuSelectionManager.defaultManager().selectedPath[0].component : all(Window.windows.find { it.showing && it.getClass().simpleName == "HeavyWeightWindow" }).find { it instanceof JPopupMenu }
                def l = popup.locationOnScreen, o = frame.rootPane.locationOnScreen
                new Rectangle((int) (l.x - o.x), (int) (l.y - o.y), popup.width, popup.height)
            })
            edt { MenuSelectionManager.defaultManager().clearSelectedPath() }
            pause(500)
        }

        step("preview") {
            def d = newDialog("hexagonal", "src")
            shootDialog("preview", d, 560, 830) {
                field(d, "nameField").text = "orders"
                def t = field(d, "tree")
                def common = TreeUtil.treeNodeTraverser((javax.swing.tree.TreeNode) t.model.root).find { it.userObject?.metaClass?.hasProperty(it.userObject, "path") && it.userObject.path.last() == "common" }
                say("common: $common")
                if (common != null) t.setNodeState(common, false)
            }
        }

        step("editor") {
            def d = newEditor("flutter")
            shootDialog("editor", d, 760, 860) { def t = field(field(d, "folderTree"), "tree"); TreeUtil.selectPath(t, t.getPathForRow(4)) }
        }

        step("settings") {
            // An edited built-in template and one of the user, as the settings store them.
            edt {
                settings.state.userTemplates = '''{"schemaVersion":1,"templates":[
                  {"id":"mvc","name":"MVC","description":"Model, view and controller","icon":"triangle",
                   "folders":[{"name":"model"},{"name":"view"},{"name":"controller"},{"name":"routes"}]},
                  {"id":"vertical-slice","name":"Vertical Slice","icon":"folders","folders":[{"name":"api"},{"name":"domain"}]}]}'''
            }
            def page = edt { cls("${PKG}.settings.GeneratorConfigurable").constructors[0].newInstance(project) }
            later { ShowSettingsUtil.instance.editConfigurable(project, page) }
            def d = null
            for (int i = 0; i < 40 && d == null; i++) { pause(250); d = edt { Window.windows.find { it instanceof JDialog && it.showing } } }
            edt { d.setSize(720, 940) }
            pause(1500)
            shot("settings", d)
            edt { DialogWrapper.findInstance(((JDialog) d).contentPane).close(DialogWrapper.CANCEL_EXIT_CODE) }
            edt { settings.state.userTemplates = null }
            pause(500)
        }

        step("team") {
            openFile(".structura.json")
            shot("team-file", frame)
            geom("editor", edt { def c = fem.selectedTextEditor.component; rectIn(c, frame.rootPane) })
            def d = newDialog("project:storefront-feature", "src")
            shootDialog("team-dialog", d, 540, 600) {
                field(d, "nameField").text = "wishlist"
                field(d, "optionBoxes").values().each { it.doClick() }
            }
            edtWrite { fem.closeFile(file(".structura.json")) }
        }

        step("hero") {
            def d = newDialog("hexagonal", "src")
            def request = shootDialog("hero-dialog", d, 560, 660) { field(d, "nameField").text = "orders" }
            expireNotifications()
            edtWrite { cls("${PKG}.ui.GenerationRunner").getField("INSTANCE").get(null).run(project, request) }
            pause(1000)
            expandProject()
            edt { ProjectView.getInstance(project).select(null, file("src/orders"), true) }
            pause(1500)
            shot("hero", frame)
        }

        say("DONE")
    } catch (Throwable t) {
        say("! capture failed: $t")
    } finally {
        app.invokeLater({ app.exit(true, true, false) } as Runnable, ModalityState.nonModal())
    }
}
