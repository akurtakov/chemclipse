/*******************************************************************************
 * Copyright (c) 2000, 2026 IBM Corporation and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     IBM Corporation - initial API and implementation
 *     Gunnar Wagenknecht - fix for bug 21756 [PropertiesView] property view sorting
 *     Simon Scholz <simon.scholz@vogella.com> - Bug 460405
 *     Rolf Theunissen <rolf.theunissen@gmail.com> - Bug 23862
 *******************************************************************************/

package org.eclipse.e4.ui.views.properties;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.eclipse.e4.core.commands.EHandlerService;
import org.eclipse.e4.core.di.annotations.CanExecute;
import org.eclipse.e4.core.di.annotations.Execute;
import org.eclipse.e4.core.di.annotations.Optional;
import org.eclipse.e4.core.services.events.IEventBroker;
import org.eclipse.e4.ui.di.Focus;
import org.eclipse.e4.ui.model.application.ui.MElementContainer;
import org.eclipse.e4.ui.model.application.ui.MUIElement;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.model.application.ui.menu.MItem;
import org.eclipse.e4.ui.services.IServiceConstants;
import org.eclipse.e4.ui.views.properties.internal.PropertiesMessages;
import org.eclipse.e4.ui.workbench.UIEvents;
import org.eclipse.jface.action.MenuManager;
import org.eclipse.jface.action.Separator;
import org.eclipse.jface.action.StatusLineManager;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.jface.resource.ResourceLocator;
import org.eclipse.jface.util.ConfigureColumns;
import org.eclipse.jface.viewers.CellEditor;
import org.eclipse.jface.viewers.ISelection;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.window.SameShellProvider;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.dnd.Clipboard;
import org.eclipse.swt.dnd.DND;
import org.eclipse.swt.dnd.DragSource;
import org.eclipse.swt.dnd.DragSourceAdapter;
import org.eclipse.swt.dnd.DragSourceEvent;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.Tree;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * The Eclipse 4 property sheet part. It presents a table of property names and
 * values obtained from the active selection
 * ({@link IServiceConstants#ACTIVE_SELECTION}) of the other parts.
 * <p>
 * The objects in the selection provide their properties through an
 * {@link IPropertySource} adapter (or by implementing
 * <code>IPropertySource</code> directly), or through an
 * {@link IPropertySourceProvider} set with
 * {@link #setPropertySourceProvider(IPropertySourceProvider)}. When the active
 * part has no structured selection, the part's object is shown instead, so it
 * can provide properties through an adapter too.
 * </p>
 * <p>
 * Contribute it to the application model as a part with the contribution URI
 * <code>bundleclass://org.eclipse.e4.ui.views.properties/org.eclipse.e4.ui.views.properties.PropertySheet</code>.
 * The tool bar and view menu items are model items using the handlers of this
 * package and the element ids defined here, see
 * <code>examples/properties_view.e4xmi</code>.
 * </p>
 *
 * @noextend This class is not intended to be subclassed by clients.
 * @noinstantiate This class is not intended to be instantiated by clients.
 */
public class PropertySheet {

	/**
	 * The element id of the property sheet part.
	 */
	public static final String ID = "org.eclipse.e4.ui.views.properties.PropertySheet"; //$NON-NLS-1$

	/**
	 * The element id of the check item that shows or hides categories.
	 */
	public static final String CATEGORIES_ITEM_ID = ID + ".categories"; //$NON-NLS-1$

	/**
	 * The element id of the check item that shows or hides advanced properties.
	 */
	public static final String ADVANCED_ITEM_ID = ID + ".advanced"; //$NON-NLS-1$

	/**
	 * The element id of the check item that pins the sheet to its selection.
	 */
	public static final String PIN_ITEM_ID = ID + ".pin"; //$NON-NLS-1$

	/**
	 * The element id of the item that restores the default value.
	 */
	public static final String RESTORE_DEFAULT_ITEM_ID = ID + ".restoreDefault"; //$NON-NLS-1$

	private static final String ICONS_PATH = "$nl$/icons/full/"; //$NON-NLS-1$

	@Inject
	private MPart part;

	@Inject
	private IEventBroker eventBroker;

	@Inject
	private EHandlerService handlerService;

	private PropertySheetViewer viewer;

	private PropertySheetSorter sorter;

	private IPropertySheetEntry rootEntry;

	private IPropertySourceProvider provider;

	private Label descriptionLabel;

	private StatusLineManager statusLineManager;

	private Clipboard clipboard;

	private DefaultsAction defaultsAction;

	private CopyPropertyAction copyAction;

	private boolean pinned;

	private MPart sourcePart;

	private Object currentSelection;

	private MPart currentPart;

	/**
	 * Creates the controls of the property sheet.
	 *
	 * @param parent the parent composite
	 */
	@PostConstruct
	public void createPartControl(Composite parent) {
		GridLayout layout = new GridLayout();
		layout.marginWidth = 0;
		layout.marginHeight = 0;
		layout.verticalSpacing = 0;
		parent.setLayout(layout);

		descriptionLabel = new Label(parent, SWT.NONE);
		GridData descriptionData = createExcludedData();
		descriptionData.horizontalIndent = 4;
		descriptionLabel.setLayoutData(descriptionData);
		descriptionLabel.setVisible(false);

		// create a new viewer
		viewer = new PropertySheetViewer(parent);
		viewer.getControl().setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
		viewer.setSorter(sorter);

		// set the model for the viewer
		if (rootEntry == null) {
			// create a new root
			PropertySheetEntry root = new PropertySheetEntry();
			if (provider != null) {
				// set the property source provider
				root.setPropertySourceProvider(provider);
			}
			rootEntry = root;
		}
		viewer.setRootEntry(rootEntry);
		viewer.addSelectionChangedListener(event -> handleEntrySelection(event.getSelection()));
		initDragAndDrop();
		makeActions();

		// Create the popup menu for the part.
		MenuManager menuMgr = new MenuManager("#PopupMenu"); //$NON-NLS-1$
		menuMgr.add(copyAction);
		menuMgr.add(new Separator());
		menuMgr.add(defaultsAction);
		Menu menu = menuMgr.createContextMenu(viewer.getControl());
		viewer.getControl().setMenu(menu);

		createStatusLine(parent);
		activateEditHandlers();
		applyItemStates();
		showSelection();
	}

	/**
	 * Disposes of the entries and resources of this property sheet.
	 */
	@PreDestroy
	public void dispose() {
		sourcePart = null;
		currentPart = null;
		currentSelection = null;
		if (rootEntry != null) {
			rootEntry.dispose();
			rootEntry = null;
		}
		if (clipboard != null) {
			clipboard.dispose();
			clipboard = null;
		}
		if (statusLineManager != null) {
			statusLineManager.dispose();
			statusLineManager = null;
		}
		if (viewer != null) {
			viewer.dispose();
			viewer = null;
		}
		if (defaultsAction != null) {
			defaultsAction.viewer = null;
			defaultsAction = null;
		}
		if (copyAction != null) {
			copyAction.viewer = null;
			copyAction = null;
		}
		sorter = null;
		provider = null;
	}

	/**
	 * Sets the focus to the property table.
	 */
	@Focus
	public void setFocus() {
		viewer.getControl().setFocus();
	}

	/**
	 * Tracks the active selection and shows its properties, unless this sheet
	 * is pinned or is the active part itself.
	 *
	 * @param selection  the active selection
	 * @param activePart the active part
	 */
	@Inject
	public void selectionChanged(@Optional @Named(IServiceConstants.ACTIVE_SELECTION) Object selection,
			@Optional @Named(IServiceConstants.ACTIVE_PART) MPart activePart) {
		if (activePart == null || activePart == part) {
			return;
		}
		currentPart = activePart;
		currentSelection = selection;
		if (!pinned) {
			showSelection();
		}
	}

	private void showSelection() {
		if (viewer == null || currentPart == null) {
			return;
		}
		sourcePart = currentPart;
		// change the viewer input since the selection has changed.
		viewer.setInput(toInput(currentSelection, currentPart));
		updateDescription();
	}

	private static Object[] toInput(Object selection, MPart activePart) {
		if (selection instanceof IStructuredSelection structuredSelection) {
			if (!structuredSelection.isEmpty()) {
				return structuredSelection.toArray();
			}
		} else if (selection instanceof Object[] array) {
			if (array.length > 0) {
				return array;
			}
		} else if (selection != null && !(selection instanceof ISelection)) {
			return new Object[] { selection };
		}
		// Many people expect to see the properties for the current part.
		// Therefore set the part's object as input, such that adapters can be
		// used to provide the properties for the part.
		Object object = activePart.getObject();
		return object != null ? new Object[] { object } : new Object[0];
	}

	private void updateDescription() {
		if (descriptionLabel == null || descriptionLabel.isDisposed()) {
			return;
		}
		boolean visible = pinned && sourcePart != null;
		descriptionLabel.setText(visible ? NLS.bind(PropertiesMessages.Selection_description, sourcePart.getLocalizedLabel()) : ""); //$NON-NLS-1$
		setVisible(descriptionLabel, visible);
	}

	/**
	 * Handles a selection change in the entry table.
	 *
	 * @param selection the new selection
	 */
	public void handleEntrySelection(ISelection selection) {
		if (copyAction != null) {
			copyAction.setEnabled(!selection.isEmpty());
		}
		if (defaultsAction != null) {
			// see if item is editable
			defaultsAction.setEnabled(!selection.isEmpty() && viewer.getActiveCellEditor() != null);
		}
		eventBroker.send(UIEvents.REQUEST_ENABLEMENT_UPDATE_TOPIC, RESTORE_DEFAULT_ITEM_ID);
	}

	/**
	 * Adds drag and drop support.
	 */
	protected void initDragAndDrop() {
		int operations = DND.DROP_COPY;
		Transfer[] transferTypes = new Transfer[] { TextTransfer.getInstance() };
		DragSource dragSource = new DragSource(viewer.getControl(), operations);
		dragSource.setTransfer(transferTypes);
		dragSource.addDragListener(new DragSourceAdapter() {
			@Override
			public void dragSetData(DragSourceEvent event) {
				performDragSetData(event);
			}
		});
	}

	/**
	 * The user is attempting to drag. Add the appropriate data to the event.
	 *
	 * @param event The event sent from the drag and drop support.
	 */
	void performDragSetData(DragSourceEvent event) {
		// Get the selected property
		IStructuredSelection selection = (IStructuredSelection) viewer.getSelection();
		if (selection.isEmpty()) {
			return;
		}
		// Assume single selection
		IPropertySheetEntry entry = (IPropertySheetEntry) selection.getFirstElement();

		// Place text as the data
		StringBuilder buffer = new StringBuilder();
		buffer.append(entry.getDisplayName());
		buffer.append("\t"); //$NON-NLS-1$
		buffer.append(entry.getValueAsString());

		event.data = buffer.toString();
	}

	/**
	 * Make action objects.
	 */
	private void makeActions() {
		// Restore Default Value
		defaultsAction = new DefaultsAction(viewer, "defaults"); //$NON-NLS-1$
		defaultsAction.setText(PropertiesMessages.Defaults_text);
		defaultsAction.setToolTipText(PropertiesMessages.Defaults_toolTip);
		defaultsAction.setImageDescriptor(createImageDescriptor("elcl16/defaults_ps.svg")); //$NON-NLS-1$
		defaultsAction.setEnabled(false);

		// Copy
		clipboard = new Clipboard(viewer.getControl().getDisplay());
		copyAction = new CopyPropertyAction(viewer, "copy", clipboard); //$NON-NLS-1$
		copyAction.setText(PropertiesMessages.CopyProperty_text);
		copyAction.setImageDescriptor(createImageDescriptor("etool16/copy_edit.svg")); //$NON-NLS-1$
		copyAction.setEnabled(false);
	}

	private ImageDescriptor createImageDescriptor(String relativeIconPath) {
		return ResourceLocator.imageDescriptorFromBundle(PropertySheet.class, ICONS_PATH + relativeIconPath).orElse(null);
	}

	/**
	 * Creates a status line below the table. It shows the description of the
	 * selected property and the error message of the active cell editor, and
	 * is hidden while there is nothing to show.
	 */
	private void createStatusLine(Composite parent) {
		statusLineManager = new StatusLineManager() {
			private String message;
			private String errorMessage;

			@Override
			public void setMessage(String newMessage) {
				message = newMessage;
				super.setMessage(newMessage);
				updateVisibility();
			}

			@Override
			public void setMessage(Image image, String newMessage) {
				message = newMessage;
				super.setMessage(image, newMessage);
				updateVisibility();
			}

			@Override
			public void setErrorMessage(String newMessage) {
				errorMessage = newMessage;
				super.setErrorMessage(newMessage);
				updateVisibility();
			}

			@Override
			public void setErrorMessage(Image image, String newMessage) {
				errorMessage = newMessage;
				super.setErrorMessage(image, newMessage);
				updateVisibility();
			}

			private void updateVisibility() {
				Control control = getControl();
				if (control != null && !control.isDisposed()) {
					setVisible(control, hasText(message) || hasText(errorMessage));
				}
			}
		};
		Control statusLine = statusLineManager.createControl(parent);
		statusLine.setLayoutData(createExcludedData());
		statusLine.setVisible(false);
		viewer.setStatusLineManager(statusLineManager);
	}

	private static boolean hasText(String text) {
		return text != null && !text.isEmpty();
	}

	private static GridData createExcludedData() {
		GridData data = new GridData(SWT.FILL, SWT.CENTER, true, false);
		data.exclude = true;
		return data;
	}

	private static void setVisible(Control control, boolean visible) {
		if (control.getVisible() == visible) {
			return;
		}
		((GridData) control.getLayoutData()).exclude = !visible;
		control.setVisible(visible);
		control.getParent().layout(true, true);
	}

	/**
	 * Registers handlers for the standard edit commands, active while this part
	 * is active. They act on the active cell editor, and copy the selected
	 * property when no cell editor has the focus.
	 */
	private void activateEditHandlers() {
		activateEditHandler("org.eclipse.ui.edit.copy", CellEditor::isCopyEnabled, CellEditor::performCopy); //$NON-NLS-1$
		activateEditHandler("org.eclipse.ui.edit.cut", CellEditor::isCutEnabled, CellEditor::performCut); //$NON-NLS-1$
		activateEditHandler("org.eclipse.ui.edit.paste", CellEditor::isPasteEnabled, CellEditor::performPaste); //$NON-NLS-1$
		activateEditHandler("org.eclipse.ui.edit.delete", CellEditor::isDeleteEnabled, CellEditor::performDelete); //$NON-NLS-1$
		activateEditHandler("org.eclipse.ui.edit.selectAll", CellEditor::isSelectAllEnabled, CellEditor::performSelectAll); //$NON-NLS-1$
		activateEditHandler("org.eclipse.ui.edit.undo", CellEditor::isUndoEnabled, CellEditor::performUndo); //$NON-NLS-1$
		activateEditHandler("org.eclipse.ui.edit.redo", CellEditor::isRedoEnabled, CellEditor::performRedo); //$NON-NLS-1$
	}

	private void activateEditHandler(String commandId, Predicate<CellEditor> enabled, Consumer<CellEditor> action) {
		boolean copy = commandId.endsWith(".copy"); //$NON-NLS-1$
		handlerService.activateHandler(commandId, new Object() {
			@CanExecute
			public boolean canExecute() {
				CellEditor cellEditor = getFocusedCellEditor();
				if (cellEditor != null) {
					return enabled.test(cellEditor);
				}
				return copy && copyAction != null && copyAction.isEnabled();
			}

			@Execute
			public void execute() {
				CellEditor cellEditor = getFocusedCellEditor();
				if (cellEditor != null) {
					action.accept(cellEditor);
				} else if (copy && copyAction != null) {
					copyAction.run();
				}
			}
		});
	}

	private CellEditor getFocusedCellEditor() {
		if (viewer == null) {
			return null;
		}
		CellEditor cellEditor = viewer.getActiveCellEditor();
		if (cellEditor == null || cellEditor.getControl() == null) {
			return null;
		}
		Control focusControl = cellEditor.getControl().getDisplay().getFocusControl();
		for (Control control = focusControl; control != null; control = control.getParent()) {
			if (control == cellEditor.getControl()) {
				return cellEditor;
			}
		}
		return null;
	}

	/**
	 * Applies the state of the check items in the part's tool bar and menus,
	 * which the application model may have persisted.
	 */
	private void applyItemStates() {
		applyItemStates(part.getToolbar());
		part.getMenus().forEach(this::applyItemStates);
	}

	private void applyItemStates(MUIElement element) {
		if (element instanceof MItem item && item.getElementId() != null) {
			switch (item.getElementId()) {
			case CATEGORIES_ITEM_ID -> setShowCategories(item.isSelected());
			case ADVANCED_ITEM_ID -> setShowAdvanced(item.isSelected());
			case PIN_ITEM_ID -> setPinned(item.isSelected());
			default -> {
				// no state to apply
			}
			}
		} else if (element instanceof MElementContainer<?> container) {
			List<? extends MUIElement> children = container.getChildren();
			children.forEach(this::applyItemStates);
		}
	}

	/**
	 * Shows or hides the property categories.
	 *
	 * @param show <code>true</code> to show the categories
	 */
	public void setShowCategories(boolean show) {
		viewer.deactivateCellEditor();
		if (show) {
			viewer.showCategories();
		} else {
			viewer.hideCategories();
		}
	}

	/**
	 * Shows or hides the advanced (expert) properties.
	 *
	 * @param show <code>true</code> to show the advanced properties
	 */
	public void setShowAdvanced(boolean show) {
		viewer.deactivateCellEditor();
		if (show) {
			viewer.showExpert();
		} else {
			viewer.hideExpert();
		}
	}

	/**
	 * Pins this property sheet to its current input, or unpins it and shows the
	 * properties of the current selection.
	 *
	 * @param pinned whether this sheet should be pinned
	 */
	public void setPinned(boolean pinned) {
		this.pinned = pinned;
		if (pinned) {
			updateDescription();
		} else {
			showSelection();
			updateDescription();
		}
	}

	/**
	 * Returns whether this property sheet is pinned to its current input.
	 *
	 * @return <code>true</code> if the sheet is pinned
	 */
	public boolean isPinned() {
		return pinned;
	}

	/**
	 * Returns whether the selected property can be reset to its default value.
	 *
	 * @return <code>true</code> if the default value can be restored
	 */
	public boolean canRestoreDefault() {
		return defaultsAction != null && defaultsAction.isEnabled();
	}

	/**
	 * Resets the selected property to its default value.
	 */
	public void restoreDefault() {
		if (canRestoreDefault()) {
			defaultsAction.run();
		}
	}

	/**
	 * Opens the dialog to configure the columns of the property table.
	 */
	public void configureColumns() {
		Tree tree = (Tree) viewer.getControl();
		ConfigureColumns.forTree(tree, new SameShellProvider(tree));
	}

	/**
	 * Updates the model for the viewer.
	 * <p>
	 * Note that this means ensuring that the model reflects the state of the
	 * current viewer input.
	 * </p>
	 */
	public void refresh() {
		if (viewer == null) {
			return;
		}
		// calling setInput on the viewer will cause the model to refresh
		viewer.setInput(viewer.getInput());
	}

	/**
	 * Sets the given property source provider as the property source provider.
	 * <p>
	 * Calling this method is only valid if you are using this sheet's default
	 * root entry.
	 * </p>
	 *
	 * @param newProvider the property source provider
	 */
	public void setPropertySourceProvider(IPropertySourceProvider newProvider) {
		provider = newProvider;
		if (rootEntry instanceof PropertySheetEntry propertySheetEntry) {
			propertySheetEntry.setPropertySourceProvider(provider);
			if (viewer != null) {
				// the following will trigger an update
				viewer.setRootEntry(rootEntry);
			}
		}
	}

	/**
	 * Sets the given entry as the model for the sheet.
	 *
	 * @param entry the root entry
	 */
	public void setRootEntry(IPropertySheetEntry entry) {
		rootEntry = entry;
		if (viewer != null) {
			// the following will trigger an update
			viewer.setRootEntry(rootEntry);
		}
	}

	/**
	 * Sets the sorter used for sorting categories and entries in the viewer of
	 * this sheet.
	 * <p>
	 * The default sorter sorts categories and entries alphabetically.
	 * </p>
	 *
	 * @param sorter the sorter to set (<code>null</code> will reset to the
	 *               default sorter)
	 */
	public void setSorter(PropertySheetSorter sorter) {
		this.sorter = sorter;
		if (viewer != null) {
			viewer.setSorter(sorter);

			// the following will trigger an update
			if (null != viewer.getRootEntry()) {
				viewer.setRootEntry(rootEntry);
			}
		}
	}
}
