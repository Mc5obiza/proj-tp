import org.springframework.cloud.contract.spec.Contract

Contract.make {
	name 'doctor availability by date'
	request {
		method GET()
		urlPath('/doctors/7/availability') {
			queryParameters {
				parameter 'date': '2030-01-02'
			}
		}
	}
	response {
		status OK()
		headers {
			contentType(applicationJson())
		}
		body([[id: 10, doctorId: 7, startTime: '2030-01-02T09:00:00', endTime: '2030-01-02T09:30:00',
			   status: 'AVAILABLE']])
	}
}