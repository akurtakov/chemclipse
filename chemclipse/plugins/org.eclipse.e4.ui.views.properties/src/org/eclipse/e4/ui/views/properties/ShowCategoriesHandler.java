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

import org.eclipse.e4.core.di.annotations.Execute;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.model.application.ui.menu.MItem;

/**
 * Handler of the check item {@link PropertySheet#CATEGORIES_ITEM_ID}, which
 * shows or hides the property categories.
 */
public class ShowCategoriesHandler {

	/**
	 * Applies the state of the check item to the property sheet.
	 *
	 * @param part the property sheet part
	 * @param item the check item
	 */
	@Execute
	public void execute(MPart part, MItem item) {
		if (part.getObject() instanceof PropertySheet propertySheet) {
			propertySheet.setShowCategories(item.isSelected());
		}
	}
}
