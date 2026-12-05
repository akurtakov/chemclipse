/*******************************************************************************
 * Copyright (c) 2026 Lablicate GmbH.
 *
 * This program and the accompanying materials are made
 * available under the terms of the Eclipse Public License 2.0
 * which is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 * Aleksandar Kurtakov - initial API and implementation
 *******************************************************************************/
package org.eclipse.e4.ui.views.properties;

import org.eclipse.e4.core.di.annotations.CanExecute;
import org.eclipse.e4.core.di.annotations.Execute;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;

/**
 * Handler of the item {@link PropertySheet#RESTORE_DEFAULT_ITEM_ID}, which
 * resets the selected property to its default value.
 */
public class RestoreDefaultHandler {

	/**
	 * Returns whether the selected property can be reset.
	 *
	 * @param part the property sheet part
	 * @return <code>true</code> if the default value can be restored
	 */
	@CanExecute
	public boolean canExecute(MPart part) {
		return part.getObject() instanceof PropertySheet propertySheet && propertySheet.canRestoreDefault();
	}

	/**
	 * Resets the selected property to its default value.
	 *
	 * @param part the property sheet part
	 */
	@Execute
	public void execute(MPart part) {
		if (part.getObject() instanceof PropertySheet propertySheet) {
			propertySheet.restoreDefault();
		}
	}
}
