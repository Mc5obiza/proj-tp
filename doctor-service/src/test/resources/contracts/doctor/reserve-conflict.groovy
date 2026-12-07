import org.springframework.cloud.contract.spec.Contract

Contract.make {
	name 'reserve already reserved slot'
	request {
		method PUT()
		url('/slots/11/reserve')
	}
	response {
		status CONFLICT()
		headers {
			contentType(applicationJson())
		}
		body([error: 'The slot is already reserved'])
	}
}