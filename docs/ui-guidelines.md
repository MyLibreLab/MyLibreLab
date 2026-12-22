# User interface guidelines

- [Goal](#goal)
- [Findings and priorities](#findings-and-priorities)
- [Rules](#rules)
- [Where to find what](#where-to-find-what)
- [What has moved](#what-has-moved)

## Goal

Somebody who knows LabVIEW, but not MyLibreLab, finds an element, connects it, runs the VM and saves it without a manual. The design changes the program around the diagram and how the editor draws, never the content: positions, sizes and pins in `.vlogic` files and the front panels of the users stay as they are.

## Findings and priorities

The main tasks were done in the real program at 1280x800, before and after the change. The times are from one Windows laptop (Java 17) and only useful for comparison.

| Task | Before | After |
|---|---|---|
| First start | 2 questions and the licence before the main window | Only the licence. The question whether to copy your own elements appears only if there are some |
| Start | Grey area, documentation shows `???` | Start page: new project, open, recent VMs, examples by topic |
| Open an example | Menu, file dialog, go to the folder of the program, choose the project, expand the tree, double click | One click on the start page |
| Create a project and its VM | Dialog, expand the project, double click the VM | Dialog, the main VM opens itself |
| Find an element | About 40 icons without names per category, no search | Names, categories, search with LabVIEW terms (`while loop`, `case structure`, `waveform chart`) |
| Insert an element | Click the icon, click the panel | The same, or drag and drop, or `Enter` in the search, or `Ctrl+Space` in the panel |
| Cancel inserting or connecting | Right click, not explained | `Esc` as well, the status bar says so |
| Connect | A beep if it does not work | Possible targets are marked. If a pin does not fit, the reason is shown beside the mouse |
| Set a property | Narrow table with cut off names, a value was lost without `Enter` | Groups, units and ranges. Leaving the field is enough, invalid values are marked |
| Run, debug, stop | Small icons without text, the state was not visible | Buttons with text, the state is always visible in the status bar |

| Measurement (median of 4 alternating runs) | Before | After |
|---|---|---|
| Opening a small / large VM | 560 / 1130 ms | 360 / 760 ms |
| Changing between circuit and front panel and back with a selected element, small / large VM | 335 / 315 ms | 30 / 31 ms |
| Repainted area if one element changes, small / large VM | 58 / 74 times its size | 2 / 3 times its size |
| Selecting an element with a click, small / large VM | 24 / 22 ms | 18 / 17 ms |
| Start until the window is ready | 3.9 s, longest block 1.9 s | 4.0 s, longest block 2.0 s |
| Moving an element one step and back, small / large VM | 5.0 / 8.9 ms | 4.2 / 8.6 ms |
| Painting the visible part of a circuit, small / large VM | 2.2 / 3.8 ms | 2.4 / 3.7 ms |
| Work of the periodic timer (every 300 ms), small / large VM | 2.3 / 8.8 ms | 2.0 / 7.5 ms |

The last four are not better, the differences are within the variation. Changing the panel was measured in three further runs after the properties of the selected element are shown at once. While a VM is opened, the longest block of the UI thread is 40 to 110 ms (before 20 to 40 ms), because the tab is now created on the UI thread as Swing demands and not in the background.
Open, the most valuable first:

1. Zoom, fit to window and panning with the mouse. The elements are Swing components with their own mouse handling, so this belongs to the new editor view (issue 75).
2. The start: the main window needs one long block of the UI thread to be built (about 2 s).
3. The undo history saves the whole VM on the UI thread after each change (about 25 ms for a large VM).
4. The remaining dialogs still have their old layout. They should become modules (issue 90), one at a time.
5. The names in the palette are English now, but the names of the folders of the elements and many captions in the example VMs are still German or Spanish (issue 17). VMs refer to the folders, so those can not simply be renamed.

## Rules

### Layout

- Distances are multiples of 4 px: 4 between a label and its icon, 8 inside a group and at the border, 16 between groups.
- Use layout managers. No `setBounds`, no `setLayout(null)`, no fixed sizes for texts. Everything has to work at 1280x720 and with 200 % scaling.
- The tools to choose from are on the left, the work is in the middle, the properties of the selection are on the right, the state is at the bottom.
- The layout of the window is remembered. A window never opens outside of the visible screens (`WindowLayout`).

### Colours

- Colours come from the theme: `ThemeColors` or the keys of Darklaf. No `new Color(...)` in the user interface, no colours chosen for the light theme only.
- Texts have a contrast of at least 4.5:1, icons and lines of at least 3:1. `ThemeColors` corrects the colours of the theme if necessary.
- A colour is never the only information. The states of a VM have different shapes and texts, arrays have dashed wires, targets of a wire have a ring.
- The front panel belongs to the document: its background and the elements which draw themselves do not depend on the theme. Only elements made of standard controls, such as the button, take the colours of the theme. The circuit panel is white in the light themes and light gray in the dark ones (`CanvasColors`), but only on the screen of the editor: files, prints and pictures stay white. See [Why the circuit panel is not dark](#why-the-circuit-panel-is-not-dark).
- The colours of the wires are defined in `VSDataType` and explained in *Window > Datatype-Legend*. Do not give them another meaning.

#### Why the circuit panel is not dark

Elements draw themselves, mostly with black lines and texts on a transparent background. This is part of more than 100 elements and of the elements of the users, so the program can not change it. On a dark panel black has a contrast of 1.5, the frames, values and names disappear:

![A circuit on a dark panel, names and frames are not visible](images/circuit-dark-rejected.png)

On the gray panel (`#d0d0d0`) black has a contrast of 13.6. Wires and pins are darkened until their contrast is at least 3 again:

![The same circuit on the gray panel](images/circuit-gray.png)

A dark panel needs elements which ask for their colours. New elements should not assume that the panel is white.
### Icons and texts

- Icons are SVG files in `AllIcons`, 16 px, which take their colours from the theme. Draw them yourself or use a licence compatible with the GPL-3.0 and note the origin. No icons or designs of LabVIEW or National Instruments.
- An icon without a text needs a tooltip. The tooltip contains the shortcut.
- Texts are in `messages.properties`, in English, in sentence case and short. Name the action (*Create project*), not *OK*, if there is room for it.
- An empty area says what to do next. An error says what happened and what the user can do. No beeps.

### Dialogs

- Do not open a dialog at the start or for something which can be undone.
- The default button is on the right side of the main text and is triggered by `Enter`, `Esc` cancels. Order: confirm, cancel.
- Check values while they are entered and mark the wrong one, do not reject the dialog as a whole.
- The proposed directory is one of the user, never the one of the program.

### Speed

- Only Swing and short calculations run on the UI thread. Files, the compiler and the network run in a `SwingWorker`. Aim for less than 50 ms per event, more than 200 ms need a sign in the status bar.
- Repaint the changed area: `repaint(x, y, width, height)`, not `repaint()`. In `paintComponent` only draw what is within the clip. Never load or scale images there.
- Measure before and after. Do not call something faster without numbers.

### Keyboard

- Everything can be reached by keyboard and the focus is visible.
- Shortcuts are bound with `UIUtil.menuShortcut`, so that they use `Command` on macOS. Existing shortcuts are not changed.

## Where to find what

| Part | Classes in `com.github.mylibrelab` |
|---|---|
| Arrangement of the main window | `ui.main.MainWindowPanel`, `ui.main.WindowLayout` |
| Start page, examples, recent files | `ui.main.StartPageModule`, `ui.main.ExampleTopic` with `examples.txt`, `project.RecentFiles` |
| Tool bar, status bar, legend | `ui.main.MainToolBar`, `ui.main.StatusBar`, `ui.main.DataTypeLegend` |
| Palette, search, quick insertion | `ui.palette`, other words for elements in `palette-synonyms.properties` |
| Rules for connections | `ui.canvas.PinConnection` |
| Colours | `ui.ThemeColors` |

New views are modules: a class extending `DefaultApplicationModule` with a `ViewProviderFor` its view. `ui.palette` is an example.

## What has moved

| Before | Now |
|---|---|
| Palette above the panels | *Elements* on the left. It belongs to the visible panel, circuit or front |
| Create, edit and delete elements in the context menu of the palette | Button with the wrench in *Elements* |
| Project tree | *Projects* on the left |
| Property editor and documentation on the left | On the right |
| Question for the directory of your own elements at the first start | `MyLibreLab/UserElements` in your home directory. The options can change it |
| Legend as a picture | Window with the current colours, it can stay open |

All menu entries and shortcuts are still available.
