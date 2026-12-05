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

/**
 * Handler that opens the dialog to configure the columns of the property
 * sheet.
 */
public class ConfigureColumnsHandler {

	/**
	 * Opens the dialog to configure the columns.
	 *
	 * @param part the property sheet part
	 */
	@Execute
	public void execute(MPart part) {
		if (part.getObject() instanceof PropertySheet propertySheet) {
			propertySheet.configureColumns();
		}
	}
}
